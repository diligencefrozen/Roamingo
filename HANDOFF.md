# Roamingo — Codex Handoff V2
**Status:** Final pre-development handoff for MVP
**Purpose:** Single source of truth before Codex implementation
**Working product name:** Roamingo
**Core principle:** Simple consumer UX, disciplined backend, low-cost infrastructure

---

# 0. Product Summary

Roamingo is a **global travel map and place-tracking app**.

Users can:

- color countries and regions they have visited
- mark places as `VISITED`, `WANT_TO_VISIT`, or saved to `MyList`
- browse/search existing OpenStreetMap-backed places
- add missing places when OSM coverage is incomplete
- review places
- sign in and restore their map, MyList, visited places, and reviews from cloud backup

Roamingo is intentionally **not** a social network in MVP.

There is:

- no community feed
- no comments
- no chat
- no follow system
- no general discussion board

The differentiator is:

> **Global map coverage + explicit travel states + user-added missing places + cloud-backed personal travel data.**

---

# 1. Product Evaluation Rules

Every proposed feature must be evaluated against these three questions:

1. **Can it eventually make money?**
2. **Is it fun to use?**
3. **Does it provide meaningful real-world engineering experience?**

MVP monetization is deferred.

The product should first prove:

- people enjoy coloring/tracking
- people save locations
- people return
- people add missing places
- people write reviews
- user-generated place data improves coverage

---

# 2. Product Identity

## Name
**Roamingo**

Concept:
- `roaming` + `flamingo`
- playful travel brand
- mascot-friendly
- globally understandable

## Working tagline
**Color where you roam.**

## Product statement
> A global travel map where users color where they have been, save places, review locations, and add missing places that the base map does not provide.

---

# 3. MVP Core Features

The MVP has exactly these major product pillars.

## 3.1 Map Coloring
Users can mark geographic regions as:

- `VISITED`
- `WANT_TO_VISIT`
- unset

Visited regions are visually colored on the map.

Color is a visual reward, but the state must also be shown explicitly with text/icons.

Example:

```text
Tokyo
✓ Visited

Hokkaido
☆ Want to Visit

Okinawa
○ Not Visited
```

## 3.2 MyList / Place Tracking
Users can:

- save a place
- mark a place as visited
- mark a place as want-to-visit
- keep an optional personal note
- optionally store visited date

## 3.3 User-Added Missing Places
When OSM/provider results do not contain a real place, users can add it.

User-added places are **first-class Roamingo data** and must be permanently stored in the database.

This is especially important in countries where OSM POI coverage is incomplete.

## 3.4 Place Reviews
Users can review a place.

MVP review fields:

- rating
- review text
- created time
- updated time

One review per user per place is preferred for MVP.

---

# 4. Explicitly Out of Scope

Do not implement:

- community feed
- community posts
- community comments
- chat
- direct messages
- follower system
- profile social graph
- forum
- general-purpose board
- subscriptions
- payments
- ads
- AI features
- itinerary generation
- achievements / XP
- custom collections
- continuous GPS history
- automatic background travel detection
- Kafka
- Redis
- Elasticsearch
- Kubernetes
- microservices
- CQRS
- event sourcing
- full raw OSM ingestion
- global OSM POI mirroring

These may be reconsidered later only after real usage exists.

---

# 5. Architecture Overview

```text
Android App
Kotlin + Jetpack Compose
        │
        │ HTTPS
        ▼
Spring Boot Backend
Java 21
        │
        ├──────────────► OSM / compatible provider
        │                    place lookup
        │
        ├──────────────► Static map assets
        │                    boundaries / geometry
        │
        ▼
Neon PostgreSQL
        │
        ├── users
        ├── user region state
        ├── MyList / place state
        ├── user-added places
        ├── interacted OSM place snapshots
        ├── reviews
        └── sessions
```

Important:

**Android must never connect directly to Neon.**

Always:

```text
Android
   ↓ HTTPS
Spring Boot
   ↓
Neon
```

---

# 6. Technology Stack

## Android
- Kotlin
- Android Studio
- Jetpack Compose
- ViewModel
- Coroutines
- Flow
- Room
- Retrofit or equivalent stable HTTP client
- MapLibre-compatible map rendering

## Backend
- Java 21
- Spring Boot 3.5.x
- Spring MVC
- Spring Security
- Spring Data JPA
- Bean Validation
- Spring Boot Actuator
- springdoc-openapi
- Maven

## Database
- Neon PostgreSQL
- PostGIS where spatial queries are valuable
- Flyway

## Testing
- JUnit 5
- Mockito
- Testcontainers
- PostgreSQL/PostGIS integration tests

---

# 7. Database Philosophy

Neon Free has limited storage.

The goal is **not** to minimize all database usage.

The goal is:

> **Spend database space on user and product data. Avoid wasting it on reconstructable public data.**

## Store aggressively
These are core product assets:

- account data
- region coloring state
- MyList state
- visited/want-to-visit place state
- user-added places
- reviews
- moderation status
- session/security data
- user personal notes

## Do not store in bulk
These are reconstructable or external:

- full world polygons
- full country polygons
- raw OSM planet data
- all global OSM POIs
- map tiles
- unlimited API response cache
- raw access logs
- images as DB BLOBs
- full GPS history

---

# 8. Map Geometry Strategy

Map boundaries should not consume Neon storage by default.

Use versioned static geographic files.

Example:

```text
geo-data/
├── world/
│   └── world.geojson
├── JP/
│   └── level1.geojson
├── KR/
│   └── level1.geojson
└── US/
    └── level1.geojson
```

The Android app can download/cache map files separately.

The DB stores only stable region identifiers.

Example:

```text
JP-13 = Tokyo
JP-27 = Osaka
US-CA = California
```

The app reconstructs coloring from:

```text
Static region polygon
        +
Cloud-backed user state
        ↓
Colored map
```

Do **not** store the colored map image.

Store the user's state.

---

# 9. Geographic Metadata

For MVP, region metadata may live in static versioned data instead of a large database table.

At minimum every region needs a stable key:

```text
region_key
country_code
parent_region_key
level
name_en
name_local
```

The most important requirement is:

> Region identifiers must remain stable across app updates so user coloring can always be restored.

Never regenerate incompatible region IDs casually.

---

# 10. User Accounts

Users may browse/use the app as guests.

Guest state is stored in Room.

Accounts exist primarily for:

- cloud backup
- multi-device restore
- adding public missing places
- reviews

MVP account fields:

```text
id
email
password_hash
display_name
created_at
updated_at
```

Role:

```text
USER
ADMIN
```

Do not collect unnecessary personal information.

Do not request:

- legal name
- birthday
- gender
- phone number
- home address

unless a future feature genuinely requires it.

---

# 11. Authentication Security

Use Spring Security.

Implement:

- register
- login
- access token
- refresh token
- logout

Passwords:

- never plaintext
- use Argon2id or properly configured BCrypt
- only `password_hash` is stored

Refresh token storage:

```text
refresh_session
────────────────
id
user_id
token_hash
expires_at
revoked_at
created_at
```

Prefer storing a hash of refresh tokens rather than plaintext tokens.

---

# 12. User Region State

## Table: `user_region_state`

Purpose:
Cloud backup of the user's colored map.

Suggested fields:

```text
user_id
region_key
status
visited_at nullable
updated_at
```

Composite key:

```text
(user_id, region_key)
```

Statuses:

```text
VISITED
WANT_TO_VISIT
```

The map is reconstructed from these rows.

Do not store progress percentage.

Calculate progress dynamically.

---

# 13. Place Model

Roamingo supports two important place sources.

```text
OSM
USER_ADDED
```

## OSM places
An OSM result does not need to be permanently stored merely because it appeared in search.

Materialize an OSM place into Roamingo only when required.

Examples:

- user saves it to MyList
- user marks it visited
- user marks it want-to-visit
- user writes a review

## User-added places
These must always be permanently stored.

They are Roamingo-owned product data.

---

# 14. Lazy Materialization

Example:

```text
User searches cafe
        ↓
OSM result appears
        ↓
No interaction
        ↓
Do not persist
```

But:

```text
OSM cafe
   ↓
User clicks Save / Visited / Review
   ↓
Create minimal Roamingo place snapshot
   ↓
Persist user relationship
```

This prevents the database from becoming a global OSM mirror.

---

# 15. Place Table

## Table: `place`

Suggested fields:

```text
id UUID
source
external_source_id nullable

name
category

location geometry(Point, 4326)
address_text nullable

country_code
region_key nullable

status

created_by nullable

created_at
updated_at
```

Source:

```text
OSM
USER_ADDED
```

Status:

```text
PENDING
ACTIVE
REJECTED
CLOSED
DUPLICATE
```

Rules:

- OSM materialized records may usually start as `ACTIVE`
- public user-added places should start as `PENDING`
- approved user-added places become `ACTIVE`

---

# 16. User-Added Place Flow

```text
Search place
    ↓
No result
    ↓
+ Add Place
    ↓
User enters
- name
- category
- coordinates
- optional address
    ↓
POST to backend
    ↓
place(source=USER_ADDED, status=PENDING)
    ↓
Admin review
    ↓
ACTIVE / REJECTED
```

MVP does not require a sophisticated admin web dashboard.

Swagger/OpenAPI or a minimal internal admin endpoint is acceptable initially.

---

# 17. User Place / MyList

## Table: `user_place`

Suggested fields:

```text
user_id
place_id

saved
visited
want_to_visit

visited_at nullable
personal_note nullable

created_at
updated_at
```

Composite key:

```text
(user_id, place_id)
```

Rules:

- `visited=true` should normally set `want_to_visit=false`
- `saved` can remain independent
- personal note is private to the owner
- owner-only access must be enforced server-side

---

# 18. Reviews

## Table: `place_review`

Suggested fields:

```text
id UUID
place_id
user_id

rating
body

created_at
updated_at
```

Constraint:

```text
UNIQUE(user_id, place_id)
```

Recommended rating:

```text
1..5
```

Only the review owner can edit/delete their review.

Server-side ownership validation is mandatory.

---

# 19. Place Corrections

MVP can keep correction handling minimal.

Instead of building a large revision system immediately, allow basic reports:

- wrong name
- wrong location
- wrong category
- closed
- duplicate

A small `place_report` table may be added only when needed.

Do not build community voting.

---

# 20. Database Tables — MVP Target

Core tables:

1. `users`
2. `refresh_session`
3. `user_region_state`
4. `place`
5. `user_place`
6. `place_review`

Optional only when implementation reaches moderation needs:

7. `place_report`

No community post/comment tables.

---

# 21. Privacy Model

Roamingo handles travel history and location-related data.

Security is a first-class requirement.

## Never store
- continuous GPS traces
- background movement history
- unnecessary device identifiers
- unnecessary personal profile data

## Location permission
Only request when the user explicitly needs it.

Examples:
- center map on current location
- add a missing place at current location

Do not implement silent background tracking.

---

# 22. API Authorization Rules

Frontend visibility is not security.

Every user-owned mutation must validate ownership on the server.

Examples:

```text
Modify MyList
→ authenticated user must own the record

Edit review
→ authenticated user must own the review

Delete review
→ authenticated user must own the review
```

Never trust a `user_id` submitted by the client.

Use the authenticated principal.

---

# 23. Database Credentials

Never expose Neon credentials to Android.

Never commit:

```text
DATABASE_URL
DATABASE_PASSWORD
JWT_SECRET
BACKUP_SECRET
```

Use environment variables/secrets in production.

Provide safe `.env.example` or `application-*.example.yml` files without real credentials.

---

# 24. Local-First / Cloud Backup

Guest:

```text
Android
  ↓
Room
```

Signed in:

```text
Room
  ↕
Spring Boot
  ↕
Neon
```

The server is the durable cloud backup for signed-in users.

After reinstall/login:

- restore colored regions
- restore MyList
- restore visited places
- restore want-to-visit places
- restore personal notes
- restore reviews

---

# 25. Sync Strategy

All syncable user state must have `updated_at`.

MVP conflict policy:

> **Last write wins**

Keep it deterministic and simple.

Do not build complex distributed conflict resolution.

---

# 26. OSM Strategy

OSM is a base geographic/place source.

It is not assumed to be complete.

This is particularly important in countries where many businesses/POIs are missing.

Therefore Roamingo must support:

```text
OSM Base
   +
USER_ADDED Roamingo Places
   ↓
Unified search experience
```

The Android UI should not expose raw provider response structures.

The backend should normalize results.

---

# 27. OSM Provider Boundary

Create an explicit provider abstraction.

Example concept:

```text
PlaceSearchProvider
```

Implementation may initially use an OSM-compatible service.

Reason:

- public OSM infrastructure has usage policies
- providers may change
- production scale may require a different provider
- the Android client should not depend on provider details

Unlike speculative interfaces, this is an intentional architectural boundary.

---

# 28. Search Result Rules

Unified place search should combine:

1. external OSM/provider results
2. active Roamingo `USER_ADDED` places

Prefer Roamingo active user-added places when duplicate matching strongly indicates the same real-world location.

Do not attempt advanced global deduplication in MVP.

Use practical heuristics only if needed.

---

# 29. Backup Policy

Neon is the production database, but it must not be the only recovery mechanism.

Use multiple layers.

## Layer 1 — Provider recovery
Use Neon recovery/PITR/branching capabilities available to the selected plan.

Purpose:
- accidental DELETE
- broken migration
- fast rollback

## Layer 2 — Independent logical backup
Create regular PostgreSQL dumps.

Preferred:

```text
pg_dump -Fc
```

Backup must be stored outside the production Neon database.

Use private external object storage.

## Initial cadence
Recommended starting policy:

```text
Daily backup
Keep latest 7 daily backups
Keep 4 weekly backups
```

Increase retention after real user growth.

---

# 30. Backup Priority

Highest-priority data:

```text
users
user_region_state
USER_ADDED places
user_place
place_review
refresh/session security data
```

These are not reconstructable from OSM.

OSM raw search data and static geographic assets are lower backup priority because they can be regenerated.

---

# 31. Backup Security

Database backups contain sensitive information.

Requirements:

- backup storage must be private
- no public URLs
- encryption at rest
- separate access credentials
- least-privilege access
- backup secrets never committed
- production Android app must never access backup storage
- restore operations should be restricted to administrators

---

# 32. Restore Testing

A backup that has never been restored is not trusted.

Periodically restore a backup into a temporary PostgreSQL instance.

Verify:

- user row counts
- region state row counts
- user-added place counts
- MyList counts
- review counts
- foreign key integrity
- expected PostGIS extension availability

Initially, monthly restore testing is sufficient.

---

# 33. Free-Tier Strategy

Neon Free is expected to be sufficient during early adoption.

Do not artificially degrade user experience merely to save a few bytes.

Do not:

- limit reviews to tiny text solely for DB size
- limit user-added places solely for DB size
- limit map coloring solely for DB size

Instead, save space by excluding:

- polygons
- tiles
- raw OSM bulk data
- images
- logs
- analytics dumps

**Product data deserves storage. Reconstructable data does not.**

---

# 34. Media Policy

MVP reviews do not require image upload unless explicitly approved later.

If images are added:

- do not store image binaries in Neon
- store images in object storage
- store only metadata/URL in PostgreSQL

Media storage requires its own backup policy.

---

# 35. Initial Screens

## Home
```text
My World

Countries visited
Regions visited
Places visited

[Open Map]
[MyList]
```

## Map
```text
✓ Visited
☆ Want to Visit
○ Not Visited
```

## Region
```text
Tokyo
18 / 47 etc.

[Visited]
[Want to Visit]

Places
[Search]
[+ Add Place]
```

## Place
```text
Place Name
Category
Rating

[Save]
[Visited]
[Want to Visit]

Reviews
```

## Add Place
```text
Name
Category
Location
Address (optional)

[Submit]
```

## MyList
```text
Saved
Visited
Want to Visit
```

---

# 36. API Draft

Base:

```text
/api/v1
```

## Auth

```http
POST /auth/register
POST /auth/login
POST /auth/refresh
POST /auth/logout
```

## User region state

```http
GET    /me/regions
PUT    /me/regions/{regionKey}
DELETE /me/regions/{regionKey}
```

## Places

```http
GET  /places/search
GET  /places/{placeId}
POST /places
```

## MyList

```http
GET    /me/places
PUT    /me/places/{placeId}
DELETE /me/places/{placeId}
```

## Reviews

```http
GET    /places/{placeId}/reviews
POST   /places/{placeId}/reviews
PUT    /reviews/{reviewId}
DELETE /reviews/{reviewId}
```

## Admin

```http
GET  /admin/places?status=PENDING
POST /admin/places/{placeId}/approve
POST /admin/places/{placeId}/reject
```

---

# 37. Repository Structure

```text
roamingo/
│
├── AGENTS.md
├── HANDOFF.md
├── SPEC.md
├── README.md
│
├── android/
├── backend/
├── geo-data/
│   ├── fixtures/
│   ├── processed/
│   └── scripts/
├── docs/
├── docker/
└── docker-compose.yml
```

---

# 38. Backend Package Structure

```text
com.diligencefrozen.roamingo

auth/
user/
region/
place/
review/
admin/
common/
config/
```

Each feature may contain:

```text
controller/
service/
repository/
entity/
dto/
```

Use feature-based organization.

---

# 39. Flyway Plan

Suggested migrations:

```text
V001__enable_postgis.sql
V002__create_users.sql
V003__create_refresh_session.sql
V004__create_user_region_state.sql
V005__create_place.sql
V006__create_user_place.sql
V007__create_place_review.sql
V008__create_indexes.sql
```

Optional later:

```text
V009__create_place_report.sql
```

Do not rely on Hibernate auto-DDL in production.

---

# 40. Indexing Strategy

Use indexes where they support actual queries.

Examples:

```text
users.email
user_region_state(user_id)
user_place(user_id)
place(source, external_source_id)
place(country_code, region_key)
place_review(place_id)
```

For location search, use PostGIS GiST index on:

```text
place.location
```

Do not remove useful indexes merely to save storage.

Indexes that materially improve core queries are worth the space.

---

# 41. Coding Rules for Codex

1. Read this document before implementation.
2. Inspect the existing repository.
3. Implement only the requested phase.
4. Do not silently add features.
5. Do not reintroduce community feed/posts/comments.
6. Do not expose Neon directly to Android.
7. Do not store raw passwords or raw refresh tokens.
8. Do not persist all OSM search results.
9. Persist user-added places permanently.
10. Persist OSM places only after meaningful user interaction.
11. Do not store map polygons in Neon without explicit approval.
12. Use DTOs at API boundaries.
13. Do not expose JPA entities directly.
14. Use constructor injection.
15. Avoid BaseController/BaseService/BaseRepository.
16. Do not add Redis/Kafka/Elasticsearch.
17. Run tests before reporting success.
18. Report changed files.
19. Report commands executed.
20. Report test results.
21. Report unresolved issues.
22. Never claim completion if tests fail.

---

# 42. Development Phases

## PHASE 0 — Repository Bootstrap
- monorepo folders
- backend Spring Boot project
- Android placeholder folder only
- docs
- README
- AGENTS.md

## PHASE 1 — Database Foundation
- local PostgreSQL/PostGIS
- Neon-compatible production configuration
- Flyway
- users
- refresh session
- Testcontainers
- health check

## PHASE 2 — Region State
- static region dataset contract
- stable `region_key`
- user region state
- cloud backup API
- progress calculation

## PHASE 3 — Android Shell
- Compose
- Room
- navigation
- API client
- world/region map rendering
- local region state

## PHASE 4 — Auth + Sync
- register/login/refresh/logout
- Room ↔ backend sync
- restore colored map after login

## PHASE 5 — Place Search
- provider abstraction
- OSM-compatible search
- unified place DTO
- no bulk persistence

## PHASE 6 — MyList / Place State
- save
- visited
- want-to-visit
- personal note
- lazy OSM place materialization
- cloud restore

## PHASE 7 — User-Added Places
- add missing place
- persist to Neon
- moderation status
- admin approval/rejection
- include ACTIVE user-added places in search

## PHASE 8 — Reviews
- create
- edit
- delete
- list
- owner checks

## PHASE 9 — Backup Automation
- independent `pg_dump -Fc`
- external private storage
- retention
- restore documentation
- restore test procedure

## PHASE 10 — Public Beta Hardening
- error handling
- rate limits where justified
- privacy review
- observability
- Play Store preparation
- real-user feedback loop

---

# 43. First Codex Assignment

**Do not build the entire product.**

Start with:

## PHASE 0 + PHASE 1 only

Required:

1. Create monorepo structure.
2. Create Spring Boot backend with Java 21 + Maven.
3. Add:
   - Spring Web
   - Spring Data JPA
   - Spring Security dependency
   - PostgreSQL driver
   - Hibernate Spatial
   - Flyway
   - Validation
   - Actuator
   - springdoc-openapi
   - Testcontainers
4. Add local Docker Compose PostgreSQL/PostGIS.
5. Configure:
   - local
   - test
   - production
6. Production DB config must use environment variables and be Neon-compatible.
7. Create:
   - `V001__enable_postgis.sql`
   - `V002__create_users.sql`
   - `V003__create_refresh_session.sql`
8. Add tests proving:
   - Spring context starts
   - PostgreSQL/PostGIS is reachable
   - Flyway migrations run
   - PostGIS is available
9. Add README startup instructions.
10. Do not implement:
   - Android
   - region state
   - OSM search
   - places
   - reviews
   - sync
   - user-added place workflow

Before editing:
- inspect repository
- preserve valid existing files
- report structural conflicts

After implementation:
- run tests
- report changed files
- report commands
- report test output
- report unresolved issues

---

# 44. Security Non-Negotiables

These requirements are mandatory.

- HTTPS only in production
- Android never receives DB credentials
- password hashing
- hashed refresh tokens
- server-side ownership checks
- no raw GPS history
- minimal personal data collection
- private notes never exposed publicly
- secrets only through secure environment configuration
- production backups private and encrypted
- account data must be deletable
- no stack traces returned to clients
- validate every public write endpoint
- add rate limiting when abuse becomes a real risk

---

# 45. Open Decisions — Codex Must Not Guess

Not yet finalized:

- final logo
- final flamingo mascot
- app colors
- final map tile provider
- final OSM search provider
- final Spring hosting provider
- exact backup object-storage provider
- Google/Apple social login
- image uploads
- advanced moderation UI
- monetization
- Level-2 region rollout
- custom private places

When one of these blocks implementation, request a product decision instead of inventing one.

---

# 46. MVP Success Definition

A real user must be able to:

1. install Roamingo
2. start without creating an account
3. color visited regions
4. mark want-to-visit regions
5. create an account
6. restore their colored map from cloud
7. search places
8. save places to MyList
9. mark places visited/want-to-visit
10. restore MyList on a new device
11. add a missing place
12. have the place stored permanently
13. see approved user-added places in search
14. write/edit/delete a review
15. retain all core user data after reinstall/login

The goal is not merely to finish a portfolio project.

The goal is:

> **Build a small global consumer product that is fun, useful, technically credible, cheap to operate early, and capable of growing through user-added place data.**
