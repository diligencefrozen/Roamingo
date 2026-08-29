# Geographic data

This tree will own versioned, static map boundaries and the scripts that
produce them. Static polygons stay outside Neon by default; Neon stores stable
region keys and user/product state.

Phase 0–1 establishes directory ownership only. No production geographic
dataset or ingestion pipeline is included yet.

- `fixtures/` — small test inputs added by an authorized geographic-data task
- `processed/` — versioned application-ready outputs
- `scripts/` — deterministic processing and validation tools
