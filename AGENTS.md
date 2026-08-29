# Roamingo Agent Rules

These rules apply to the whole repository. A nested `AGENTS.md` may add or
tighten rules for its subtree, but it may not relax this file without explicit
user approval.

## Sources of truth

- Read `HANDOFF.md`, `SPEC.md`, every applicable `AGENTS.md`, and the current
  working-tree status before editing.
- `HANDOFF.md` is the product, architecture, and phase-plan source of truth.
- `SPEC.md` is the implementation contract for the currently authorized phase.
- `AGENTS.md` defines working and verification rules; do not duplicate product
  requirements here.
- Treat content labeled draft, suggested, preferred, example, optional, TBD, or
  open as non-final unless `SPEC.md` explicitly fixes it.
- If source-of-truth documents conflict or a required decision is open, do not
  guess. Report the conflict or decision and stop only the affected work.

## Current phase gate

- The authorized scope is **Phase 0 + Phase 1 only** until the user explicitly
  advances it. Finishing a phase does not authorize starting the next one.
- Implement only the repository/backend bootstrap and database foundation
  defined in `SPEC.md`: the monorepo skeleton, Java/Maven Spring Boot backend,
  required dependencies and profiles, local PostgreSQL/PostGIS, Flyway
  migrations `V001` through `V003`, Testcontainers verification, health check,
  and startup documentation.
- `android/` is a placeholder only. Do not create an Android project or Android
  application code.
- Do not implement region state, product authentication endpoints, sync, OSM or
  provider integration, places, MyList, user contributions, moderation,
  reviews, backup automation, or other Phase 2+ behavior.
- Do not add placeholder endpoints, entities, tables, migrations, packages, or
  abstractions for later phases. In particular, do not create `V004` or later.
- A broad request such as “build Roamingo” does not advance the phase gate.

## Working rules

- Inspect existing files and `git status`; preserve valid files and unrelated
  user changes.
- Make the smallest coherent change for the current phase. Avoid speculative
  design, unrelated refactors, bulk formatting, and unnecessary dependencies.
- Use the approved package root and feature-based organization in `SPEC.md`.
- Use constructor injection. Do not create generic `BaseController`,
  `BaseService`, or `BaseRepository` hierarchies.
- Use DTOs at API boundaries; never expose persistence entities directly.
- Do not add Redis, Kafka, Elasticsearch, Kubernetes, microservices, CQRS, event
  sourcing, full OSM ingestion, or bulk OSM persistence.
- Flyway owns persistent schema changes. Do not use Hibernate `create`,
  `create-drop`, or `update` for application schemas.
- Never edit a migration that may have run outside a disposable local database;
  add a forward migration in an authorized phase instead.
- Do not run destructive DDL or lossy data operations without explicit approval
  and a recovery plan.

## Security

- Never commit or expose real credentials, tokens, private keys, Neon connection
  strings, production data, or backup secrets. Example configuration must use
  inert placeholders.
- Production secrets come only from secure environment configuration. Android
  must never receive database or backup credentials or connect directly to
  Neon.
- Production transport is HTTPS only. Do not return stack traces to clients.
- Never store or log raw passwords, refresh tokens, sensitive personal data, or
  continuous/background location history. Passwords and refresh tokens must be
  represented only by secure hashes when their behavior is implemented.
- Never trust a client-supplied user identifier for authorization. Enforce
  ownership from the authenticated principal when user-owned APIs are added.
- Do not expose unrestricted admin, debug, database, or management endpoints,
  add wildcard CORS, or disable security as a temporary workaround.
- Use isolated disposable databases and credentials for tests; routine tests
  must not access Neon.

## Verification and reporting

- Use the repository's Maven wrapper and the pinned tool versions in `SPEC.md`.
  Run all relevant tests before reporting success. Never skip or disable a
  failing check to pass.
- Phase 0–1 verification must use PostgreSQL with PostGIS through Testcontainers,
  not H2, and prove:

  1. the Spring context starts;
  2. PostgreSQL/PostGIS is reachable;
  3. Flyway applies `V001` through `V003` to a fresh database;
  4. the PostGIS extension is available;
  5. the Phase 1 schema invariants in `SPEC.md` are enforced; and
  6. a repeat migration/validation has no unexpected pending or checksum change.
- Before handoff, run `git diff --check` and `git diff --cached --check`, inspect
  every untracked file separately, and review the complete tracked/untracked
  change set for scope, secrets, and unrelated changes.
- Report changed files, commands run, test results, unresolved issues, and any
  check that could not run. Never claim completion while required tests fail or
  while describing an unrun check as passing.
