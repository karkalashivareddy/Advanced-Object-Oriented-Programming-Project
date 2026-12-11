# Historical LifeLink Implementation Plan — MongoDB Cutover

> Snapshot updated 2 December 2026. Current verified state and remaining release gates are tracked in [`RELEASE_READINESS_AUDIT_2026-12-11.md`](RELEASE_READINESS_AUDIT_2026-12-11.md).

**Status:** Runtime cut over to MongoDB; source-level SQL removal and final acceptance remain. Updated 2 December 2026.
**Guiding constraint:** Start MongoDB with a fresh deterministic synthetic dataset; historical PostgreSQL conversion is not required by the revised instructions. Preserve the verified PostgreSQL backup and existing volume as recovery artifacts outside the new MongoDB runtime.

**Current evidence:** Mongo Compose replica set, backend, and frontend are healthy;
the backend authenticates and serves inventory with PostgreSQL stopped. Compass
shows populated LifeLink collections and the seeded reservation-to-delivery
workflow. Mongo/backend restart persistence passed. The previous full backend
run passed 154 tests; after the synthetic delivery seed was added, one existing
allocation test exposed fixture exhaustion. A dedicated dispatch unit fixed it
and the 18-test API integration class passed; the full suite still needs rerun.

## Stage 1 — Repository audit and baseline

- [x] Inspect branch, tracked worktree, runtime, dependencies, Compose, source layout, and test suites.
- [x] Run backend tests: 135 passed, 0 failed, 0 errors, 0 skipped.
- [x] Run frontend tests: 55 passed; run TypeScript/production build successfully.
- [x] Inspect active LifeLink containers and confirm PostgreSQL is healthy.
- [x] Create and fully read a compressed PostgreSQL backup; record its SHA-256 outside the repository.
- [ ] Complete source-level inventory, endpoint authorization matrix, and security/data-flow review.

## Stage 2 — Domain and Mongo persistence design

- [x] Establish a MongoDB Testcontainers replica-set transaction test and preserve the existing Long ID convention with an atomic Mongo sequence callback.
- [x] Add Mongo documents/adapters for identity, donors, appointments, inventory, emergency requests, reservations, dispatch, notifications, audit, analytics, and idempotency.
- [ ] Complete source-level inventory of query semantics, transaction boundaries, and data ownership.
- [ ] Verify the Long sequence strategy under transactional write contention and initialize per-collection counters before application traffic.
- [ ] Design document collections and embedded/reference boundaries around actual access patterns.
- [ ] Design atomic inventory reservation updates, request transitions, uniqueness constraints, idempotency, and outbox leases.
- [ ] Record decisions and alternatives in ADRs; document schema versions, indexes, validators, retention, privacy, and deletion rules.

## Stage 3 — Mongo infrastructure and schema lifecycle

- [x] Add Spring Data MongoDB and Mongo Testcontainers dependencies.
- [x] Add a profile-scoped Mongo transaction manager and Testcontainers tests for commit/rollback.
- [x] Configure authenticated single-node MongoDB replica-set Compose service with persistent storage, idempotent primary initialization, and writable-primary readiness.
- [x] Switch the Compose backend to MongoDB and remove PostgreSQL from active services while retaining its recovery volume.
- [ ] Remove JPA/Hibernate, PostgreSQL/JDBC, H2, Flyway SQL execution, and legacy SQL adapters from the application.
- [ ] Add versioned/idempotent collection, index, and validator initialization.
- [ ] Replace H2/JPA test configuration with real MongoDB integration and transaction tests.

## Stages 4–7 — Migrate complete vertical workflows

- [x] Wire Mongo persistence for identity, organizations, memberships, refresh tokens, login attempts, persistent token revocation, and shared rate limits.
- [x] Wire Mongo persistence for donors, consent, appointments, donations, screening, inventory, locations, and movement history.
- [x] Wire Mongo persistence for emergency requests, atomic reservations, dispatch, and delivery.
- [x] Wire Mongo persistence for notifications, outbox, audit, analytics, idempotency, and geospatial donor discovery.
- [ ] Complete API-level transaction rollback, tenant-isolation, outbox-recovery, and retention coverage against Mongo.

Each workflow must keep domain invariants and authorization in Java, use Mongo-backed runtime persistence, and include real-database tests before its SQL repository is removed.

## Stage 8 — Fresh MongoDB data and runtime cutover

- [x] Seed deterministic synthetic organizations, users, donors, consent, donation, screening, inventory, requests, appointments, storage locations, reservation, delivered dispatch, notifications, and audit history.
- [x] Reconcile missing operational seed records on rerun; checked counts and workflow states in MongoDB Compass-visible collections.
- [ ] Seed operational outbox/idempotency examples where appropriate and verify all index/validator constraints.
- [ ] Preserve the verified PostgreSQL backup and existing volume outside the active Mongo runtime; do not import historical rows or delete the old volume.
- [x] Cut over the active Compose runtime without PostgreSQL reads or writes; the PostgreSQL container is stopped and volume retained.
- [x] Verify Mongo and backend restart persistence; complete a synthetic reservation-to-delivery record in Mongo.
- [ ] Remove the now-inactive JPA/Hibernate/JDBC/Flyway/PostgreSQL/H2 code and dependencies after regression tests are ported.

## Stages 9–12 — Hardening, product, operations, and evidence

- [ ] Complete threat model and security fixes; test object/function authorization, tenant isolation, token lifecycle, limits, WebSockets, and privacy.
- [ ] Audit every route's loading/error/empty states, accessibility, responsive behavior, and real API wiring.
- [ ] Measure Mongo query plans, production bundle behavior, performance, and bounded concurrency before optimizing.
- [x] Install an active GitHub Actions workflow for current backend/frontend gates and filesystem scanning.
- [ ] Update CI with MongoDB replica-set integration/concurrency tests and evidence artifacts.
- [x] Run 46 Playwright executions against the Mongo-backed API; the full interactive donation-to-delivery browser journey remains pending.
- [ ] Add reproducible Docker startup, Mongo backup/restore, safe synthetic seed data, API/schema evidence, and updated academic/product docs.
- [ ] Run end-to-end operational and negative journeys against actual persisted Mongo documents.

## Stage 13 — Independent final review

- [ ] Reinspect the complete diff, dependency graph, active configuration, repositories, indexes, transactions, authorization, Docker, tests, and docs.
- [ ] Search for residual active SQL, hidden fallbacks, incorrect claims, races, data leaks, and broken routes.
- [ ] Rerun the complete regression suite; publish only evidence actually produced.
- [ ] Update the acceptance matrix with `VERIFIED`, `IMPLEMENTED BUT NOT VERIFIED`, `PARTIALLY IMPLEMENTED`, `BLOCKED`, or `NOT IMPLEMENTED` statuses.

## Cutover guardrails

- Never reset/delete the existing database volume or overwrite its records to simplify migration.
- Do not add a parallel Mongo service and claim the application has migrated.
- Do not use mock repositories as evidence for transaction, index, geospatial, or concurrency correctness.
- Do not label CI active unless the workflow is in GitHub's recognized workflow directory.
- Keep secrets out of source, reports, screenshots, command output, and Git.
