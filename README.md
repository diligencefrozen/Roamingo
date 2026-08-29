# Roamingo

Roamingo is a global travel map and place-tracking product. The current
repository implements only the Phase 0–1 foundation: a reproducible monorepo,
Spring Boot backend bootstrap, PostgreSQL/PostGIS migrations, and integration
verification.

Product behavior and later phases are intentionally not implemented yet.

## Sources of truth

- [`HANDOFF.md`](HANDOFF.md) — product, architecture, scope, and phase plan
- [`SPEC.md`](SPEC.md) — current Phase 0–1 implementation contract
- [`AGENTS.md`](AGENTS.md) — repository-wide engineering rules

When these documents disagree, stop the affected work and resolve the conflict
instead of guessing.

## Repository layout

```text
.
├── android/       # Phase 0–1 placeholder only
├── backend/       # Java 21 / Spring Boot 3.5 backend
├── docker/        # Local infrastructure documentation
├── docs/          # Architecture and operating notes
├── geo-data/      # Future versioned static geographic assets
├── AGENTS.md
├── HANDOFF.md
├── SPEC.md
└── docker-compose.yml
```

## Phase 0–1 baseline

- Java 21
- Maven 3.9.16 through `backend/mvnw`
- Spring Boot 3.5.16
- pgJDBC 42.7.13
- PostgreSQL 16 + PostGIS 3.5
- Flyway migrations `V001`–`V003`
- Testcontainers integration tests; H2 is not used

## Prerequisites

- a Java 21 JDK
- Docker Desktop or Docker Engine with Docker Compose v2.20+
- amd64 container emulation when developing on an ARM machine; the pinned
  official PostGIS image is currently amd64-only
- `curl` for the health-check example

A machine-global Maven installation is not required.

## Local database

Create a local environment file and start PostgreSQL/PostGIS:

```bash
cp .env.example .env
docker compose up -d --wait postgres
docker compose ps
```

The committed credentials are disposable local-development defaults only. Do
not reuse them outside a local machine.

## Run the backend

```bash
set -a
source .env
set +a
cd backend
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

Verify the minimal public health endpoint:

```bash
curl --fail http://localhost:8080/actuator/health
```

Only the health endpoint is intentionally exposed in Phase 0–1. Product APIs
and authentication behavior begin in later authorized phases.

## Test

Docker must be running because the tests start an isolated PostGIS container.

```bash
cd backend
./mvnw test
```

The suite verifies Spring startup, Flyway history, PostgreSQL/PostGIS access,
schema constraints, and account-to-refresh-session cascade behavior.

## Production/Neon configuration

Run with the `production` profile and provide secrets through the environment:

```text
SPRING_PROFILES_ACTIVE=production
DATABASE_HOST=<neon-host>
DATABASE_PORT=5432
DATABASE_NAME=<database>
DATABASE_USERNAME=<secret>
DATABASE_PASSWORD=<secret>
```

The production profile constructs the JDBC URL itself so environment input
cannot weaken its fixed `sslmode=verify-full` and `channelBinding=require`
settings. Certificate and hostname verification use the Java runtime's default
CA trust store. Android must never receive these values or connect directly to
Neon.

## Stop local infrastructure

```bash
docker compose down
```

The named database volume is preserved. Remove it only when intentionally
resetting disposable local data.

## Current boundary

Phase 0–1 does **not** include an Android project, authentication endpoints,
region state, sync, OSM/provider integration, places, MyList, contributions,
moderation, reviews, or backup automation. See `HANDOFF.md` for the ordered
phase plan.
