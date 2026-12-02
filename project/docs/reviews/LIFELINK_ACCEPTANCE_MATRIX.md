# LifeLink Acceptance Matrix — Baseline

**As of:** 2026-12-02
**Interpretation:** This is a baseline snapshot, not final migration evidence. “BLOCKED” means the acceptance item cannot pass against the current PostgreSQL implementation; it does not mean work has been attempted and failed.

| Gate / requirement | Baseline status | Evidence / remaining work |
|---|---|---|
| A — MongoDB-only runtime | **PARTIALLY VERIFIED** | Compose backend runs with the `mongodb` profile and uses Mongo for business persistence; PostgreSQL container is stopped. JPA/PostgreSQL/H2/Flyway dependencies, mappings, and adapters remain in source and must still be removed |
| A — Mongo-backed identity/auth persistence | **VERIFIED FOR CURRENT PATHS** | User, organization, membership, refresh-token, login-attempt, access-token-revocation, and shared rate-limit persistence are Mongo-backed; focused integration/security tests pass and demo login works on the Mongo Compose backend |
| A — Replica-set transactions | **PARTIALLY VERIFIED** | Testcontainers replica-set commit/rollback tests pass; the local Compose replica set is healthy and supports application workflows, but complete API transaction/rollback coverage remains |
| A — Mongo indexes and validators | **PARTIALLY IMPLEMENTED** | Migrated identity, donor, and operational documents declare indexes, including donor 2dsphere and outbox/idempotency indexes; runtime auto-index creation is configured. Collection JSON-schema validators and complete index reconciliation remain |
| A — Donor/consent/donation/screening persistence | **PARTIALLY VERIFIED** | Mongo adapters and geospatial discovery are in use; real Mongo integration tests pass. Tenant and full donor-to-inventory API workflow coverage remains |
| A — Notification/outbox/audit/analytics/idempotency persistence | **PARTIALLY VERIFIED** | Mongo adapters, idempotency storage abstraction, and persistence tests pass. Outbox recovery, retention, and API-level reconciliation remain |
| A — Existing-data reconciliation | **NOT REQUIRED BY REVISED STRATEGY** | Use fresh synthetic MongoDB data; verified PostgreSQL backup and existing volume remain preserved and are not imported |
| B — Reservation concurrency under Mongo | **VERIFIED, FOCUSED** | Real replica-set integration test runs 50 competing reservation attempts against one available unit and asserts exactly one winner; broader API contention and rollback coverage remain |
| B — Screening, release, tenant and lifecycle invariants | **IMPLEMENTED, SQL BASELINE ONLY** | Existing regression tests pass; Mongo persistence behavior remains unverified |
| C — Backend regression suite | **VERIFIED FOR CURRENT SOURCE** | Full Maven suite after the dedicated dispatch-unit seed repair: 154 passed, 0 failures/errors/skips; focused Mongo outbox/API classes: 22 passed |
| C — Mongo foundation integration tests | **VERIFIED** | 4 passed, 0 failed, 0 errors, 0 skipped; commit/rollback, ID/timestamp callbacks, and 50 concurrent sequence allocations |
| C — Frontend tests | **VERIFIED** | 57 passed after adding notification loading/error/retry coverage; TypeScript and production build passed, with existing bundle-size warning |
| C — TypeScript and production build | **VERIFIED** | `npm run build` passed; bundle-size warnings remain |
| C — Browser E2E | **PARTIALLY VERIFIED** | 46 Playwright runs passed across Chrome and Edge against the Mongo-backed Compose API; full interactive donation-to-delivery workflow remains untested |
| C — Accessibility/browser/device evidence | **NOT RUN** | No current scan or responsive/browser matrix captured in this pass |
| D — Current local Docker health | **VERIFIED, MONGODB STACK** | MongoDB, rebuilt backend, and frontend containers are healthy; backend and SPA returned HTTP 200 with the PostgreSQL container stopped |
| D — Dedicated authenticated MongoDB replica set | **VERIFIED** | `lifelink-mongo` is healthy on host port 27019 with a persistent volume, idempotent `rs0` initialization, primary readiness, app-scoped credentials, and verified Compass host/backend replica-set connection forms |
| D — Mongo persistence across restart | **PARTIALLY VERIFIED** | Mongo data survives prior container recreation; the current seeded main database is persisted and visible, but a fresh full app+Mongo restart check remains |
| D — Backup/restore | **PARTIALLY VERIFIED** | Existing PostgreSQL backup was fully read and checksum recorded; Mongo backup/restore is not implemented |
| E — Functional UX and real data | **PARTIALLY VERIFIED** | Frontend tests/build pass; the active SPA/backend are healthy and Mongo contains synthetic operational records; route-by-route authenticated browser exercise remains |
| E — Analytics source/correctness | **PARTIALLY VERIFIED** | Page uses analytics API; aggregation correctness was not independently reconciled in this pass |
| F — Java/AOOP academic mapping | **EXISTING, NOT RE-AUDITED** | Prior docs exist; class-by-class mapping must be refreshed after migration |
| Active GitHub Actions | **IMPLEMENTED, NOT EXECUTED** | `.github/workflows/lifelink-ci.yml` now runs backend verify, frontend build/tests, and Trivy; it is not Mongo-aware and GitHub execution is not yet observed |
| Final independent audit | **NOT RUN** | Required after implementation and final regression suite |

No final `VERIFIED` verdict is assigned to the MongoDB migration or to the complete application.
