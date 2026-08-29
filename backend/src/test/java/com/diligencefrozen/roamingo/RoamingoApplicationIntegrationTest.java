package com.diligencefrozen.roamingo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class RoamingoApplicationIntegrationTest {

    private static final String POSTGIS_IMAGE_REFERENCE =
            "postgis/postgis:16-3.5@sha256:8828b03e9a95269f808abe62aa83215b22a2d3710f54a55e8040327b7b5f9932";

    private static final DockerImageName POSTGIS_IMAGE = DockerImageName
            .parse(POSTGIS_IMAGE_REFERENCE)
            .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(POSTGIS_IMAGE)
            .withDatabaseName("roamingo_test")
            .withUsername("roamingo_test")
            .withPassword("roamingo_test")
            // The image initializes PostGIS itself. Remove it first so V001 must create it.
            .withInitScript("drop-preinstalled-postgis.sql")
            // The official PostGIS image is amd64-only; arm64 Docker Desktop needs emulation enabled.
            .withCreateContainerCmdModifier(command -> command.withPlatform("linux/amd64"));

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextStartsAndPostgresIsReachable() throws Exception {
        assertThat(applicationContext).isNotNull();
        assertThat(applicationContext.getBeansOfType(UserDetailsService.class)).isEmpty();

        try (Connection connection = dataSource.getConnection()) {
            assertThat(connection.isValid(2)).isTrue();
        }

        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SHOW server_version", String.class)).startsWith("16.");
    }

    @Test
    void healthIsPublicAndOtherRoutesAreDenied() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isForbidden());
    }

    @Test
    void migrationsInstallPostgisAndAreRepeatable() {
        List<String> expectedScripts = List.of(
                "V001__enable_postgis.sql",
                "V002__create_users.sql",
                "V003__create_refresh_session.sql");

        assertThat(successfulMigrationScripts()).containsExactlyElementsOf(expectedScripts);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT extversion FROM pg_extension WHERE extname = 'postgis'",
                String.class)).startsWith("3.5");
        assertThat(jdbcTemplate.queryForObject("SELECT PostGIS_Version()", String.class)).startsWith("3.5");

        flyway.validate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        flyway.validate();

        assertThat(successfulMigrationScripts()).containsExactlyElementsOf(expectedScripts);
    }

    @Test
    void usersSchemaEnforcesDefaultsAndConstraints() {
        assertThat(tableColumns("users")).containsExactly(
                "id",
                "email",
                "password_hash",
                "display_name",
                "role",
                "created_at",
                "updated_at");
        assertThat(columnDataType("users", "id")).isEqualTo("uuid");
        assertThat(columnDataType("users", "email")).isEqualTo("character varying");
        assertThat(columnMaximumLength("users", "email")).isEqualTo(320);
        assertThat(columnMaximumLength("users", "display_name")).isEqualTo(80);
        assertThat(columnMaximumLength("users", "role")).isEqualTo(20);
        assertThat(columnDataType("users", "created_at")).isEqualTo("timestamp with time zone");
        assertThat(columnDataType("users", "updated_at")).isEqualTo("timestamp with time zone");

        String email = uniqueEmail();
        UUID userId = insertUser(email);
        Map<String, Object> stored = jdbcTemplate.queryForMap(
                "SELECT id, role, created_at, updated_at FROM users WHERE id = ?",
                userId);

        assertThat(userId).isNotNull();
        assertThat(stored.get("role")).isEqualTo("USER");
        assertThat(stored.get("created_at")).isNotNull();
        assertThat(stored.get("updated_at")).isNotNull();
        assertThat(jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, ?)",
                uniqueEmail(),
                "hash",
                "Administrator",
                "ADMIN")).isOne();

        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, ?)",
                "MixedCase@example.com",
                "hash",
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, ?)",
                email,
                "another-hash",
                "Another Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (NULL, ?, ?)",
                "hash",
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, NULL, ?)",
                uniqueEmail(),
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, NULL)",
                uniqueEmail(),
                "hash"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, ?)",
                uniqueEmail(),
                " \t\n",
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name) VALUES (?, ?, ?)",
                uniqueEmail(),
                "hash",
                " \t\n"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, ?)",
                uniqueEmail(),
                "hash",
                "Traveller",
                "OWNER"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name, role) VALUES (?, ?, ?, NULL)",
                uniqueEmail(),
                "hash",
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name, created_at) VALUES (?, ?, ?, NULL)",
                uniqueEmail(),
                "hash",
                "Traveller"));
        assertConstraintViolation(() -> jdbcTemplate.update(
                "INSERT INTO users (email, password_hash, display_name, updated_at) VALUES (?, ?, ?, NULL)",
                uniqueEmail(),
                "hash",
                "Traveller"));
    }

    @Test
    void refreshSessionSchemaEnforcesConstraintsAndUserDeleteCascade() {
        assertThat(tableColumns("refresh_session")).containsExactly(
                "id",
                "user_id",
                "token_hash",
                "expires_at",
                "revoked_at",
                "created_at");
        assertThat(columnDataType("refresh_session", "id")).isEqualTo("uuid");
        assertThat(columnDataType("refresh_session", "user_id")).isEqualTo("uuid");
        assertThat(columnDataType("refresh_session", "token_hash")).isEqualTo("character");
        assertThat(columnMaximumLength("refresh_session", "token_hash")).isEqualTo(64);
        assertThat(columnDataType("refresh_session", "expires_at")).isEqualTo("timestamp with time zone");
        assertThat(columnDataType("refresh_session", "revoked_at")).isEqualTo("timestamp with time zone");
        assertThat(columnDataType("refresh_session", "created_at")).isEqualTo("timestamp with time zone");

        UUID userId = insertUser(uniqueEmail());
        OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC).withNano(0);
        String tokenHash = uniqueTokenHash();
        UUID sessionId = insertSessionWithDefaults(userId, tokenHash, createdAt.plusHours(1));

        assertThat(sessionId).isNotNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT created_at FROM refresh_session WHERE id = ?",
                OffsetDateTime.class,
                sessionId)).isNotNull();
        assertThat(insertSession(
                userId,
                uniqueTokenHash(),
                createdAt,
                createdAt.plusHours(1),
                createdAt)).isNotNull();

        assertConstraintViolation(() -> insertSession(
                userId,
                tokenHash,
                createdAt,
                createdAt.plusHours(2),
                null));
        assertConstraintViolation(() -> insertSession(
                userId,
                "not-a-sha256-digest",
                createdAt,
                createdAt.plusHours(2),
                null));
        assertConstraintViolation(() -> insertSession(
                userId,
                "A".repeat(64),
                createdAt,
                createdAt.plusHours(2),
                null));
        assertConstraintViolation(() -> insertSession(
                userId,
                "g".repeat(64),
                createdAt,
                createdAt.plusHours(2),
                null));
        assertConstraintViolation(() -> insertSession(
                userId,
                uniqueTokenHash(),
                createdAt,
                createdAt,
                null));
        assertConstraintViolation(() -> insertSession(
                userId,
                uniqueTokenHash(),
                createdAt,
                createdAt.plusHours(1),
                createdAt.minusSeconds(1)));
        assertConstraintViolation(() -> insertSession(
                UUID.randomUUID(),
                uniqueTokenHash(),
                createdAt,
                createdAt.plusHours(1),
                null));
        assertConstraintViolation(() -> jdbcTemplate.update(
                """
                INSERT INTO refresh_session (user_id, token_hash, expires_at)
                VALUES (?, NULL, ?)
                """,
                userId,
                createdAt.plusHours(1)));
        assertConstraintViolation(() -> jdbcTemplate.update(
                """
                INSERT INTO refresh_session (user_id, token_hash, expires_at)
                VALUES (NULL, ?, ?)
                """,
                uniqueTokenHash(),
                createdAt.plusHours(1)));
        assertConstraintViolation(() -> jdbcTemplate.update(
                """
                INSERT INTO refresh_session (user_id, token_hash, expires_at)
                VALUES (?, ?, NULL)
                """,
                userId,
                uniqueTokenHash()));
        assertConstraintViolation(() -> jdbcTemplate.update(
                """
                INSERT INTO refresh_session (user_id, token_hash, expires_at, created_at)
                VALUES (?, ?, ?, NULL)
                """,
                userId,
                uniqueTokenHash(),
                createdAt.plusHours(1)));

        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_session WHERE user_id = ?",
                Long.class,
                userId)).isZero();
    }

    private List<String> successfulMigrationScripts() {
        return jdbcTemplate.queryForList(
                """
                SELECT script
                FROM flyway_schema_history
                WHERE success AND version IS NOT NULL
                ORDER BY installed_rank
                """,
                String.class);
    }

    private List<String> tableColumns(String tableName) {
        return jdbcTemplate.queryForList(
                """
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ?
                ORDER BY ordinal_position
                """,
                String.class,
                tableName);
    }

    private String columnDataType(String tableName, String columnName) {
        return jdbcTemplate.queryForObject(
                """
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """,
                String.class,
                tableName,
                columnName);
    }

    private Integer columnMaximumLength(String tableName, String columnName) {
        return jdbcTemplate.queryForObject(
                """
                SELECT character_maximum_length
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                """,
                Integer.class,
                tableName,
                columnName);
    }

    private UUID insertUser(String email) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO users (email, password_hash, display_name)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                email,
                "argon2id-hash",
                "Traveller");
    }

    private UUID insertSession(
            UUID userId,
            String tokenHash,
            OffsetDateTime createdAt,
            OffsetDateTime expiresAt,
            OffsetDateTime revokedAt) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO refresh_session (user_id, token_hash, created_at, expires_at, revoked_at)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                userId,
                tokenHash,
                createdAt,
                expiresAt,
                revokedAt);
    }

    private UUID insertSessionWithDefaults(UUID userId, String tokenHash, OffsetDateTime expiresAt) {
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO refresh_session (user_id, token_hash, expires_at)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                UUID.class,
                userId,
                tokenHash,
                expiresAt);
    }

    private void assertConstraintViolation(Runnable operation) {
        assertThatThrownBy(operation::run)
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private String uniqueTokenHash() {
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }
}
