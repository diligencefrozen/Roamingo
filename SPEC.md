# Roamingo Implementation Specification

- **Status:** Phase 0–1 implementation contract
- **Product source of truth:** `HANDOFF.md`
- **Current implementation gate:** Phase 0 + Phase 1 only

This document narrows the product handoff into implementation contracts. It
does not replace the product definition in `HANDOFF.md`. A handoff item marked
draft, suggested, preferred, example, optional, or open is not made final merely
by being repeated here.

## 1. Phase 0 — Repository bootstrap

The repository is a monorepo with these Phase 0 roots:

```text
AGENTS.md
HANDOFF.md
SPEC.md
README.md
android/
backend/
geo-data/
  fixtures/
  processed/
  scripts/
docs/
docker/
docker-compose.yml
```

Contracts:

- `backend/` contains the Spring Boot application.
- `android/` is an empty placeholder in Phase 0–1; no Android project or product
  code is authorized yet.
- `README.md` must document prerequisites and reproducible local startup/test
  commands for the implemented foundation.
- Geographic datasets, map assets, and ingestion scripts are not required in
  Phase 0–1; the `geo-data/` directories establish ownership only.

## 2. Backend foundation

| Concern | Phase 0–1 contract |
| --- | --- |
| Language | Java 21 |
| Build | Maven 3.9.16, pinned by the Maven wrapper |
| Framework | Spring Boot 3.5.16 |
| Web | Spring MVC / Spring Web |
| Persistence | Spring Data JPA and Hibernate Spatial |
| Security foundation | Spring Security dependency; product auth behavior remains Phase 4 |
| Validation | Bean Validation |
| Operations | Spring Boot Actuator health check |
| API documentation | springdoc-openapi dependency; no product API is authorized yet |
| Database migration | Flyway |
| Database driver | PostgreSQL |
| Testing | JUnit 5, Mockito where useful, Testcontainers, PostgreSQL/PostGIS integration tests |
| Base package | `com.diligencefrozen.roamingo` |

Code is organized by feature beneath the base package. Cross-cutting bootstrap
configuration may use `common/` and `config/`; do not pre-create empty Phase 2+
feature packages.

### 2.1 Recorded Phase 1 technical decisions

The following implementation decisions are fixed for Phase 1. They are outside
the product open-decision list in `HANDOFF.md` and are recorded here so build
and schema behavior remain reproducible.

| Decision | Rationale |
| --- | --- |
| Spring Boot 3.5.16 | Pins the approved 3.5 line to a reproducible patch instead of resolving a moving `3.5.x` target. |
| Maven 3.9.16 through the wrapper | Gives local development and CI the same build runtime without relying on a machine-global Maven installation. |
| pgJDBC 42.7.13 | Overrides the Boot BOM's vulnerable 42.7.11 driver and includes the channel-binding downgrade fix from 42.7.12. |
| PostgreSQL 16 with PostGIS 3.5 | Keeps local and test database capabilities aligned on one explicit spatial database baseline. |
| `postgis/postgis:16-3.5@sha256:8828b03e9a95269f808abe62aa83215b22a2d3710f54a55e8040327b7b5f9932` | Pins Compose and Testcontainers to the same immutable image. The official image is amd64-only, so ARM development requires Docker emulation. |
| UUID primary keys | Uses opaque, globally safe identifiers suitable for future client/cloud synchronization. |
| UTC `timestamptz` | Represents instants without server-local-time ambiguity while retaining PostgreSQL time-zone-aware semantics. |
| Normalized lowercase, unique email | Establishes one canonical account identifier and prevents case-variant duplicate accounts. |
| `refresh_session.user_id` with `ON DELETE CASCADE` | Ensures refresh sessions cannot outlive the account that owns them. |

Changing one of these decisions requires an explicit implementation task and a
matching `SPEC.md` update. Version changes must update the wrapper/build,
Compose, Testcontainers, CI, and documentation references together and pass the
full Phase 1 acceptance suite. A schema-contract change after migration use
requires a new forward Flyway migration and upgrade-path verification; never
rewrite an applied `V002` or `V003`.

## 3. Runtime and configuration

The backend must support three configuration targets:

- **local:** the repository's Docker Compose PostgreSQL/PostGIS service;
- **test:** an isolated Testcontainers PostgreSQL/PostGIS instance; and
- **production:** Neon-compatible PostgreSQL configuration supplied through
  environment variables.

Contracts:

- Android never connects to PostgreSQL or Neon directly.
- No real credential or production connection value is committed.
- Safe example configuration may name required environment variables but must
  contain only inert placeholders.
- Production schema creation and evolution use Flyway, not Hibernate auto-DDL.
- Routine development and automated tests must not connect to Neon.
- Production is HTTPS-only. TLS termination/hosting is outside Phase 0–1.
- The production JDBC URL is assembled from host, port, and database environment
  values with immutable `sslmode=verify-full`, Java default-CA verification, and
  `channelBinding=require`; callers cannot supply URL query parameters that
  weaken these controls.
- Local and test databases run PostgreSQL 16 with PostGIS 3.5. Container tags
  and digests must be pinned and must not silently float to a different
  database build.

## 4. Database foundation

Phase 1 establishes PostgreSQL with PostGIS and exactly these migrations, in
this order:

```text
V001__enable_postgis.sql
V002__create_users.sql
V003__create_refresh_session.sql
```

No `V004` or later migration belongs to Phase 0–1.

### 4.1 `V001__enable_postgis.sql`

- Enables the PostGIS extension required by later spatial features.
- Must succeed on both the local/test PostGIS image and the supported Neon
  production environment.
- Tests must query the database to prove PostGIS is available after migration.

### 4.2 `users`

`V002__create_users.sql` establishes the account-storage boundary required for
future cloud backup. The logical fields fixed by `HANDOFF.md` are:

```text
id
email
password_hash
display_name
role
created_at
updated_at
```

The allowed roles are `USER` and `ADMIN`. The schema must never contain a raw
password column. Phase 1 creates persistence only; registration, login, token
issuance, account APIs, and social login are not authorized.

Schema invariants:

- `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`.
- `email VARCHAR(320) NOT NULL`, with a lowercase `CHECK` and `UNIQUE`
  constraint. Email is stored in normalized lowercase form; the database must
  reject a case-variant or duplicate value rather than relying only on a future
  application service.
- `password_hash TEXT NOT NULL`, with a check that rejects blank values. No raw
  password column or value is permitted.
- `display_name VARCHAR(80) NOT NULL`, with a check that rejects blank values.
- `role VARCHAR(20) NOT NULL DEFAULT 'USER'`, constrained to `USER` or `ADMIN`.
- `created_at TIMESTAMPTZ NOT NULL DEFAULT now()` and
  `updated_at TIMESTAMPTZ NOT NULL DEFAULT now()`. They represent UTC instants;
  the application is responsible for advancing `updated_at` when update
  behavior is introduced.

### 4.3 `refresh_session`

`V003__create_refresh_session.sql` establishes the session-storage boundary for
future authentication. Its logical fields are:

```text
id
user_id
token_hash
expires_at
revoked_at
created_at
```

`user_id` references `users`. Only a token hash may be persisted; no raw refresh
token column or seed data is allowed. Token issuance, rotation, refresh, logout,
and revocation behavior remain Phase 4.

Schema invariants:

- `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`.
- `user_id UUID NOT NULL` references `users(id) ON DELETE CASCADE`, so deleting
  an account also removes its refresh sessions.
- `token_hash CHAR(64) NOT NULL UNIQUE`, constrained to exactly 64 lowercase
  hexadecimal characters. Phase 4 will store a SHA-256 hexadecimal digest in
  this column; raw refresh tokens are forbidden.
- `expires_at TIMESTAMPTZ NOT NULL` and
  `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`, with a check requiring
  `expires_at > created_at`.
- `revoked_at TIMESTAMPTZ NULL`, with a check requiring it to be null or
  `revoked_at >= created_at`.
- All temporal values represent UTC instants.

These tables are storage foundations only. Authentication controllers,
endpoints, services, token generation, login, refresh, logout, and revocation
behavior are prohibited until Phase 4.

### 4.4 Migration invariants

- Flyway is the only application-schema migration mechanism.
- Applied migrations are immutable; later changes use new forward migrations
  after the corresponding phase is authorized.
- A fresh database must reach the current schema solely by applying `V001`
  through `V003` in order.
- A second migrate/validate pass must produce no unexpected pending migration or
  checksum mismatch.
- Hibernate schema generation must not create, update, or drop production
  schema objects.

## 5. Health and acceptance contract

Phase 0–1 is complete only when all of the following are demonstrated:

1. The Maven 3.9.16 wrapper build succeeds on Java 21 with Spring Boot 3.5.16.
2. The Spring application context starts.
3. Local PostgreSQL/PostGIS can be started from the documented Docker Compose
   workflow.
4. Testcontainers starts PostgreSQL 16 with PostGIS 3.5; H2 is not an acceptable
   substitute.
5. Flyway applies `V001`, `V002`, and `V003` to a fresh test database.
6. An integration assertion proves PostgreSQL is reachable and PostGIS is
   installed.
7. Integration tests prove the UUID defaults, lowercase/unique email rule,
   required account fields, nonblank password hash/display name, role
   constraint, session uniqueness and temporal checks, and account-to-session
   delete cascade.
8. The Actuator health check is present.
9. Production configuration is Neon-compatible and obtains secrets from the
   environment without embedding them in repository files.
10. README instructions reproduce the local startup and test workflow.

Unavailable infrastructure or a failed test is a reported blocker, not a
successful completion.

## 6. Phase boundary

The Phase 0–1 foundation must not include behavior owned by later phases:

| Earliest phase | Reserved behavior |
| --- | --- |
| Phase 2 | Static region data contract, stable `region_key`, user region state, progress, region backup API |
| Phase 3 | Android Compose/Room/navigation/API client and map rendering |
| Phase 4 | Register/login/refresh/logout and Room-to-cloud synchronization |
| Phase 5 | Place provider abstraction, OSM-compatible search, unified place DTO |
| Phase 6 | Place persistence, MyList, visit states, notes, lazy OSM materialization |
| Phase 7 | User-added places, moderation, admin approval/rejection, unified search overlay |
| Phase 8 | Review creation/edit/delete/list and ownership enforcement |
| Phase 9 | Backup automation, external storage, retention, restore procedure |
| Phase 10 | Beta hardening, justified rate limits, privacy/observability/store preparation |

The following remain out of MVP unless `HANDOFF.md` is explicitly revised:
social feeds, posts/comments/chat/follows, payments/ads/subscriptions, AI and
itinerary features, achievements, custom collections, background travel
tracking, full OSM ingestion/mirroring, Redis, Kafka, Elasticsearch,
Kubernetes, microservices, CQRS, and event sourcing.

## 7. Open decisions

These product decisions are explicitly open. They must not be inferred or used
to broaden Phase 0–1:

- final logo, flamingo mascot, app colors, and map tile provider;
- final OSM search provider;
- final Spring hosting provider;
- backup object-storage provider;
- Google/Apple social login;
- image uploads;
- advanced moderation UI;
- monetization;
- Level-2 region rollout; and
- custom private places.

Unlisted internal Phase 0–1 details, such as Maven artifact coordinates,
property names, local disposable credentials, and health-endpoint exposure
configuration, are delegated to the Phase 0–1 implementation task. They are not
product open decisions and do not authorize new product behavior. Choose the
smallest secure convention, pin externally significant values in build or
configuration, and keep management exposure to the minimum needed for the
required health check.
