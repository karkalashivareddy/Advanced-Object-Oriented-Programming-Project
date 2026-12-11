# LifeLink Master Engineering Audit — Baseline

> Historical baseline dated 2 December 2026. This audit predates subsequent MongoDB runtime verification and hardening. The current release decision and verification are in [`RELEASE_READINESS_AUDIT_2026-12-11.md`](RELEASE_READINESS_AUDIT_2026-12-11.md).

**Audit date:** 2026-12-02
**Branch:** `feature/lifelink-bloodstream-experience`
**HEAD:** `860ff0f` (`docs: add professional animated READMEs`)
**Scope of this pass:** repository/runtime baseline, persistence architecture, tests, and first-pass route/API inventory. This is not the final independent audit.

## Executive finding

The MongoDB migration has started in source, but only its infrastructure foundation is implemented. A MongoDB starter, profile-scoped `MongoTransactionManager`, Long ID sequence callback, and replica-set integration tests now exist. No business repository or application workflow has been switched to MongoDB. PostgreSQL/JPA remains authoritative at runtime; this is a material gap against the requested end state, not evidence that the present PostgreSQL application is unusable.

The repository was clean at the start of baseline capture. The current feature branch has no upstream configured and its HEAD matches `origin/main`. The PostgreSQL backup was saved outside the repository in session-private storage, fully read by `pg_restore`, and SHA-256 verified. Subsequent implementation changed only tracked source/configuration and added source/docs files; no branch, remote, running container, PostgreSQL volume, or backup was modified.

## Baseline and environment

| Item | Observed baseline |
|---|---|
| Backend | 127 Java source files; Spring Boot 3.5.16; Java target 21 |
| Persistence | Spring Data JPA/Hibernate, Flyway, PostgreSQL 16; H2 is the default in-memory datasource |
| Frontend | React 19, TypeScript, Vite; 112 TypeScript/TSX source files |
| Backend tests | Baseline: 135 passed; after Mongo foundation changes: 139 passed, 0 failed, 0 errors, 0 skipped |
| Frontend tests | `npm test`: 55 passed across 11 files |
| Frontend build | `npm run build`: passed; emitted chunk-size warnings for 602.79 kB and 426.19 kB minified chunks |
| E2E/browser | Not run in this baseline pass |
| Local toolchain | Java 25 host JDK; Maven executable absent, Maven wrapper available; Node 24.19.0, npm 11.17.0; Docker 29.10.1, Compose 5.8.1 |
| Local containers | Existing `lifelink-db`, `lifelink-backend`, and `lifelink-frontend` were running and healthy when inspected |
| Existing database | 23 public tables. Notable row counts: 202 audit events, 197 refresh tokens, 9 blood units, 5 emergency requests, 6 users, 2 organizations |
| Database backup | `lifelink-postgres-pre-migration-20261202.dump` in the session `files` directory; archive listing and full decompression succeeded; SHA-256 `FE53B0BE6507FE973C59785944A1A0EAA412A503C73DC19DE85F883C9916518A` |

The backup path is deliberately outside Git. Per the revised implementation instruction, the migrated application will use a fresh synthetic MongoDB database rather than importing PostgreSQL history. Keep the existing PostgreSQL backup and volume intact as recovery artifacts; they are not to be deleted or used as Mongo seed data.

## Confirmed findings

### P0 — Requested MongoDB-only persistence is not implemented

- `project/backend/pom.xml` now declares Spring Data MongoDB and MongoDB Testcontainers, but still declares JPA, Flyway/PostgreSQL, H2, and PostgreSQL Testcontainers.
- `project/backend/src/main/resources/application.yml:6-24` configures a default H2 datasource, JPA validation, and Flyway. `application-postgres.yml:2-8` activates PostgreSQL and Flyway.
- `project/docker/docker-compose.yml:8-17,47-49` starts PostgreSQL and configures the backend to use it.
- The source search found 185 JPA/SQL/PostgreSQL references across 58 backend source/configuration files. Mongo persistence code currently covers only the transaction manager, sequence generator, and base-entity callback; none of those 58 application persistence paths has been migrated.
- **Impact:** PostgreSQL is the authoritative runtime database today; adding MongoDB without migrating every business workflow would create dual persistence and fail the requested objective.

### P1 — MongoDB transaction foundation is verified, but not application workflows

`MongoTransactionInfrastructureTest` uses Testcontainers' MongoDB replica set and verifies multi-document commit, rollback, generated Long IDs, persistence timestamps, and 50 concurrent sequence allocations. These tests establish infrastructure behavior only; they do not prove any LifeLink business transaction, repository, or endpoint uses MongoDB.

### P0 — Existing data requires controlled migration and reconciliation

The running database has operational records, including audit history, refresh tokens, users, organizations, emergency requests, donations, and inventory. The verified backup is a necessary rollback/reconciliation artifact, not permission to discard or overwrite source data. The observed counts are a snapshot and must be remeasured at the actual cutover point.

### P1 — Repository semantics include locking and SQL-specific operations

- `BloodUnitRepository.java:18` and `EmergencyRequestRepository.java:17` use pessimistic write locks; equivalent MongoDB conditional writes/version checks and real replica-set tests are required.
- `ReservationRepository.java:28-32` uses native SQL updates for active-unit uniqueness.
- `DonorProfileRepository.java:~100-120` contains a native Haversine query and joins consent records; this needs a privacy-preserving geospatial Mongo query and consent enforcement, not a mechanical annotation change.
- Authentication, lifecycle, reservation, inventory, and dispatch services use transactional flows. Transaction behavior must be re-established and tested on a Mongo replica set before the SQL path is removed.

### P1 — Current database integration tests remain SQL-shaped

The backend test profile uses H2 and Flyway (`project/backend/src/test/resources/application-test.yml`), while Testcontainers currently declares PostgreSQL. Passing the 135-test suite verifies the existing SQL implementation only; it is not evidence for Mongo transaction, index, validation, or concurrency behavior.

### P2 — CI workflow is active but not yet Mongo-aware

The existing CI template has now been installed at `.github/workflows/lifelink-ci.yml`, where GitHub can discover it for pushes to the configured default branches and pull requests. It runs Java 21 Maven verification, frontend install/build/tests, and Trivy scanning. It still exercises the current SQL application and has no MongoDB service, Mongo integration tests, browser E2E, or evidence artifact upload; GitHub execution has not yet been observed.

### P2 — Production build has oversized JavaScript chunks

The verified build passes but warns about a 602.79 kB main chunk and a 426.19 kB chart chunk (minified, before gzip). The chart component is dynamically imported by `DeferredBarChartView`; measurement on a production browser build is still needed before deciding whether further splitting is warranted.

## First-pass route/API traceability

All authenticated routes are nested under `ProtectedRoute` and `AppShell` in `project/frontend/src/App.tsx`. The table records the page's primary API group and its current backend controller/service/repository path; individual action-level authorization and request/response semantics remain to be audited.

| Frontend route | API group used by page | Controller → service → persistence entry point |
|---|---|---|
| `/` | public landing; no operational API | None |
| `/login`, `/register` | `/auth/*` | `AuthController` → `AuthService` → `UserRepository`, `RefreshTokenRepository`, `LoginAttemptRepository` |
| `/app/dashboard` | analytics, inventory, emergency requests, dispatches, reservations, donations, donors | `AnalyticsController` → `AnalyticsService` → `AnalyticsReadRepository`; respective module controllers/services/repositories |
| `/app/inventory` | `/inventory/*`, `/organizations` | `InventoryController` → `InventoryService` → `BloodUnitRepository`, movement/location repositories |
| `/app/donors`, `/app/donors/nearby` | `/donors/*`, `/users`, `/organizations` | `DonorController` / `DonorDiscoveryController` → donor services → donor/profile/consent repositories |
| `/app/donations` | `/donations/*`, donors, organizations, audit logs | `DonationController` → `DonationService` → donation/screening repositories; inventory updates through inventory service |
| `/app/requests` | `/emergency-requests/*` | `EmergencyRequestController` → `EmergencyRequestService` → request/event repositories |
| `/app/allocations` | `/allocations/*`, `/emergency-requests/*` | `AllocationController` → `AllocationService` → request and inventory repositories |
| `/app/reservations` | `/reservations/*`, inventory, emergency requests | `ReservationController` → `ReservationService` → reservation, unit, request repositories |
| `/app/dispatch` | `/dispatches/*`, reservations, emergency requests, organizations | `DispatchController` → `DispatchService` → dispatch/reservation/request repositories |
| `/app/notifications` | `/notifications/*` | `NotificationController` → `NotificationService` → notification/outbox repositories |
| `/app/audit` | `/audit-logs`, `/users` | `AuditController` → `AuditService` → `AuditEventRepository` |
| `/app/analytics` | `/analytics/*`, organizations | `AnalyticsController` → `AnalyticsService` → `AnalyticsReadRepository` |
| `/app/admin/users` | `/users/*` | `UserController` → `UserService` → `UserRepository` |
| `/app/admin/organizations` | `/organizations/*`, `/users` | `OrganizationController` → `OrganizationService` → organization/membership repositories |
| `/app/profile` | authenticated identity/profile APIs | `AuthController` / `UserController` → identity services → user/profile repositories |

## Unverified areas and limits

This pass did not complete the requested exhaustive security threat model, authorization matrix, per-action trace, browser/device audit, accessibility review, geospatial edge-case review, dependency scan, load test, MongoDB architecture, data transformation, or E2E journey. Those are explicitly tracked in `LIFELINK_IMPLEMENTATION_PLAN.md`; no security, clinical, compliance, or production-readiness conclusion is implied.
