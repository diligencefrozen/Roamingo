# Local infrastructure

The repository root `docker-compose.yml` runs the Phase 1 PostgreSQL 16 +
PostGIS 3.5 development database. The backend itself runs from the Maven
wrapper and is not containerized in this phase.

The Compose database and Testcontainers database share the same pinned PostGIS
image digest. The official image is currently amd64-only, so Compose and the
integration suite request `linux/amd64`; ARM hosts must enable Docker's amd64
emulation. Production deployment and hosting-provider configuration remain
open decisions outside Phase 0–1.
