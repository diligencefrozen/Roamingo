package com.diligencefrozen.roamingo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

class ProductionDatabaseConfigurationTest {

    @Test
    void jdbcUrlPinsCertificateVerificationAndChannelBinding() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource(
                "testEnvironment",
                Map.of(
                        "DATABASE_HOST", "ep-example.neon.tech",
                        "DATABASE_NAME", "roamingo",
                        "DATABASE_USERNAME", "roamingo_owner",
                        "DATABASE_PASSWORD", "inert-test-value")));

        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        loader.load(
                        "production",
                        new ClassPathResource("application-production.yml"))
                .forEach(environment.getPropertySources()::addLast);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo(
                        "jdbc:postgresql://ep-example.neon.tech:5432/roamingo"
                                + "?sslmode=verify-full"
                                + "&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory"
                                + "&channelBinding=require");
        assertThat(environment.getProperty("spring.datasource.username"))
                .isEqualTo("roamingo_owner");
        assertThat(environment.getProperty("spring.datasource.password"))
                .isEqualTo("inert-test-value");
    }
}
