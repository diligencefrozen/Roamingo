# Roamingo architecture

`HANDOFF.md` is authoritative for product behavior. This document gives a
compact engineering map of the module and data boundaries.

## System boundary

```text
Android (local Room state)
        |
        | HTTPS only
        v
Spring Boot API
        |--------------------> OSM-compatible place provider (future Phase 5)
        |--------------------> versioned static map assets (future Phase 2/3)
        v
Neon PostgreSQL/PostGIS
```

Android never connects directly to Neon. Provider responses are normalized by
the backend, and static polygons remain outside the production database by
default.

## Data ownership

Store durable product data in PostgreSQL:

- accounts and refresh-session hashes;
- region and place state owned by a signed-in user;
- user-added places and moderation state;
- interacted OSM place snapshots created by lazy materialization;
- private notes and reviews.

Do not bulk-store reconstructable data:

- global polygons and map tiles;
- raw OSM planet data or every search result;
- images as database BLOBs;
- raw access logs or continuous GPS history.

## Repository modules

- `backend/` owns HTTP, security, domain behavior, persistence, and provider
  boundaries. Features are organized beneath `com.diligencefrozen.roamingo`.
- `android/` will own the Compose application and Room cache once Phase 3 is
  authorized.
- `geo-data/` owns stable region metadata, static boundaries, and deterministic
  processing scripts once Phase 2 is authorized.
- `docker/` and `docker-compose.yml` own disposable local infrastructure only.
- `docs/` records cross-module architecture and operating decisions without
  replacing `HANDOFF.md` or `SPEC.md`.

## Current implementation slice

Only Phase 0–1 is active. The backend contains bootstrap configuration, a
health-only public surface, database migrations for `users` and
`refresh_session`, and integration verification. No product endpoint or
later-phase domain scaffold belongs in the current codebase.

## Evolution rule

Advance one explicit phase at a time. When a phase changes a persistent or
public contract, update `SPEC.md`, add forward-only Flyway migrations, and add
tests that prove both fresh installation and the supported upgrade path.
