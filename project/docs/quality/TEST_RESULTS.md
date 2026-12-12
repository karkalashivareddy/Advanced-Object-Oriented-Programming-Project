# LifeLink Verified Test Results

## Current working-tree verification — 12 December 2026

This section records tests run against the uncommitted working tree on branch
`release/lifelink-readiness-2026-12`, based at
`54bfd4123d42a6a0518bcd62e96765770eeb8f14`. It is separate from the successful
hosted checks recorded below, which ran on earlier commits.

| Area | Command or evidence | Result |
| --- | --- | --- |
| Backend full suite | `project/backend: .\mvnw.cmd -B verify` before the final user-list bounds change | **168 tests, 0 failures, 0 errors, 0 skipped.** |
| Backend post-change regression | `project/backend: .\mvnw.cmd -B '-Dtest=UserServiceScopingTest,ControllerValidationTest' test` | **13 tests, 0 failures, 0 errors, 0 skipped** after user-list offset, search and sort validation. The full suite was not rerun after this final backend edit. |
| Isolated MongoDB 7 auth concurrency probe | Synthetic same-user and mixed-user login batches before/after `MongoSequenceGenerator.next` was marked `Propagation.NOT_SUPPORTED` | Before: 6 concurrent same-user logins yielded **1 × HTTP 200, 5 × HTTP 409**; 8 mixed-user logins yielded **1 × HTTP 200, 7 × HTTP 409** with MongoDB error 112 `TransientTransactionError`. After: **6/6** same-user and **8/8** mixed-user requests returned HTTP 200; slowest observed login was **2.68 s**. After warm-up, liveness returned in **11–12 ms** and readiness in **10–22 ms**. These are isolated local probe results, not hosted or production load-test results. |
| Frontend unit tests | `project/frontend: npm test -- --run` | **59 tests across 14 files passed.** |
| Frontend typecheck/build | `npm run typecheck`; `npm run build` | Both passed. The latest build's largest chunk is `AnalyticsBarChart` at 426.34 kB raw / 122.88 kB gzip; Vite emitted no >500 kB warning. |
| Initial shared-runtime Playwright run | `project/frontend: npm run test:e2e` | **Failed in the overloaded shared Docker runtime:** 50 executions across Chrome and Edge; 40 passed and 10 failed before authenticated routes loaded. This earlier attempt is retained in [runtime failure record](../evidence/PLAYWRIGHT_RUNTIME_FAILURES_2026-12-12.md). |
| Fresh isolated-source Playwright run | `project/frontend: npm run test:e2e`, Chrome and Edge, isolated MongoDB 7 source | **50/50 executions passed.** This run followed the Mongo sequence-generator correction. It verifies the browser checks in the current suite against the isolated source database; it is not a full donor-to-delivery browser journey or a post-restore Playwright run. |
| Route transition regression | `npx playwright test e2e/landing.spec.ts --grep "route changes have no loading overlays" --project=chrome --workers=1 --reporter=line` | **1 passed.** Confirms route overlays and the top scroll-progress line are absent in the rebuilt frontend source served by Vite. The Docker endpoint was unresponsive and this was not a direct Docker-container check. |
| Docker-served public routes | One-off headless Chrome against `http://127.0.0.1:15173` after copying the current `dist` bundle into `lifelink-frontend` | Landing and login loaded with HTTP 200, zero route-progress/wipe/scroll selectors, and zero page errors. Container and local `index.html` SHA-256 values matched. [Login screenshot](../evidence/screenshots/docker-login-static-route-2026-12-12.png). |
| Earlier shared Docker authentication probe | One-off Chrome sign-in using the synthetic admin fixture | No login API response or navigation within 45 seconds while the shared MongoDB runtime was unresponsive. This is superseded by the isolated concurrency and restored-application checks below. |
| MongoDB backup/restore | Isolated MongoDB 7.0.50 source and separate clean replica-set target; MongoDB Database Tools 100.20.1 | **185/185 documents, 24/24 collections, 67/67 indexes; zero source/target differences.** Restore refused overwrite by default. Archive SHA-256: `3c46b51685e0148e0e84808f5d0fe0dc803a2d11f188c7934d343377be1dbb7f`. See [backup/restore evidence](../deployment/MONGODB_BACKUP_RESTORE.md). |
| Application against restored database | `SEED_DEMO_DATA=false`, isolated backend on `127.0.0.1:18102` | Synthetic account login HTTP 200; inventory page showed 10 units; analytics overview succeeded; bank inventory HTTP 200; hospital inventory HTTP 403; donor appointment POST then GET returned persisted `id=2`. Credentials and tokens are not recorded. |
| Dockerfile build/runtime | Compose Dockerfile rebuild, `docker cp` bundle refresh, and local HTTP probes | Dockerfile rebuild did not complete because image pulls stalled and the attempt was canceled before Compose recreation. Direct frontend returned HTTP 200; `/actuator/health` returned HTTP 200 in 9.7 seconds. The admin login still received no response within 45 seconds. This gate remains open. |
| Git hygiene | `git diff --check` | Passed. |

No full donor-to-delivery browser test, authenticated-route accessibility audit,
Lighthouse/Core Web Vitals run, or current-commit hosted CI run has been completed.
The isolated current-suite Playwright gate passed; do not interpret that as the
complete business lifecycle or full authenticated accessibility verification.
This record makes no staging, production, clinical, or legal-compliance claim.

## Historical main-branch release-readiness verification — 11 December 2026

Current repository state at this verification: `main` at `b21eea717306c0aa3edcb141ed3cb6b6b4dc4f0e`. Hosted run [`48799298033`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48799298033) passed all four jobs: backend Maven `verify` (156 tests, 0 failures/errors/skips), frontend dependency audit/typecheck/Vitest (57 tests)/production build, Trivy filesystem scan, and Docker builds plus Critical/High Trivy scans of both runtime images. CI uploaded `backend-test-reports` (artifact `16528298649`), `backend-verified-jar` (`16528982391`), `frontend-test-reports` (`16529635957`), and CycloneDX SBOMs (`lifelink-image-sboms`, artifact `16528828170`). The container build reuses the verified backend artifact, avoiding a second Maven Central resolution. An earlier image scan found 12 High Alpine package findings; `apk upgrade --no-cache` in each runtime stage fixed the image gate without suppressing findings. An earlier Maven Central 429 caused by concurrent Maven/Trivy resolution was fixed by job ordering/cache/offline scanning. Historical records below retain their original dates and scope.

| Area | Command | Result |
| --- | --- | --- |
| Backend suite | `project/backend: .\mvnw.cmd -B -ntp test`; hosted `mvn -B -ntp verify` | **156 passed, 0 failures, 0 errors, 0 skips** on Spring Boot 4.2.0; hosted `verify` passed. |
| Mongo/PostgreSQL regressions | Focused Testcontainers selection including inventory contention, transactions and PostgreSQL adapters | **27 passed, 0 failures, 0 errors, 0 skips** after MongoDB 7.0.50 pin and test context cleanup. |
| Frontend tests | `project/frontend: npm test -- --reporter=default --reporter=junit --outputFile=test-results/junit.xml` | **57 passed across 11 files**; JUnit report generated. Vitest worker count is capped at 2 to avoid unbounded local memory use. |
| Frontend production build | `project/frontend: npm run build` | Passed after removing eager prefetch of authenticated dashboard/chart route chunks. Main chunk 602.47 kB raw / 190.95 kB gzip; chart chunk 426.19 kB raw / 122.82 kB gzip; Vite still warns above 500 kB. |
| Frontend typecheck and dependency audit | `npm run typecheck`; `npm audit --audit-level=high` | Both passed; **0 npm vulnerabilities** after updating the `websocket-driver` override and lockfile to 0.8.3. |
| CI workflow | `.github/workflows/lifelink-ci.yml` | Hosted run `48799298033` at `b21eea717306c0aa3edcb141ed3cb6b6b4dc4f0e`: all four jobs passed, including both image scans and report/SBOM artifact publication. |
| Mongo runtime | Mongo replica-set Testcontainers | Core persistence, transaction and contention tests passed. No clean-environment backup/restore was performed. |
| E2E/browser/accessibility | Existing records only | No browser E2E, Firefox/WebKit, or authenticated-route axe run was executed in this verification. Historical evidence below remains scoped to its recorded date and environment. |

The final backend run is recorded in Surefire reports and `project/backend/target/release-verification.log` (ignored). This record does not claim production readiness.

## Follow-up fresh-Mongo runtime verification — 11 December 2026

The release-hardening branch added a Chromium Playwright job that starts the MongoDB replica-set and backend from the verified application JAR, with synthetic demo data in its unique CI volume. The first run failed during Spring initialization because Boot 4 SQL auto-configuration exclusions still named Boot 3 classes; Hibernate tried to validate SQL tables in the Mongo-only profile. The profile now excludes the Boot 4 JDBC, Hibernate, JPA repository, and Flyway auto-configuration classes. Hosted run [`48807936821`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48807936821) passed all five workflow jobs at commit `74db171aa44e84430ad1575adb56a013e11b6cf2`: backend (156 tests), frontend (57 tests), Trivy filesystem, fresh MongoDB/Chromium (23 tests in 45.3 seconds), and backend/frontend image builds and scans with artifact publication. This verifies clean Mongo-profile startup and the existing route/authentication/interaction/public axe checks; it is not the complete donor-to-delivery lifecycle, full authenticated accessibility audit, restore test, or production evidence.

## Historical MongoDB cutover verification — 2 December 2026

Branch `feature/lifelink-bloodstream-experience`, base HEAD `860ff0f`;
implementation remains uncommitted. PostgreSQL is stopped, the existing
recovery volume is retained, and Compose backend/frontend/MongoDB are healthy.

| Area | Command / evidence | Result |
| --- | --- | --- |
| Mongo runtime | Compose with `SPRING_PROFILES_ACTIVE=mongodb`; backend and frontend health checks after rebuilding current source | Passed; backend and frontend returned HTTP 200; MongoDB, backend and frontend containers are healthy |
| Mongo Compass data | Authenticated `mongosh` query against `lifelink` after the latest backend rebuild | 24 populated collections; 22 users, 17 donor profiles, 10 units, 2 requests, 1 appointment, 1 reservation, 1 delivered dispatch, 2 storage locations; deterministic delivery outbox event is `PROCESSED`; 3 notifications |
| Persistence restart | Restarted Mongo and backend containers; checked health/login and counts before the latest outbox seed change | Passed; existing seed data remained and additive seeding did not duplicate the completed dispatch |
| Reservation contention | `MongoInventoryLifecycleIntegrationTest` | 50 concurrent claims; exactly one reservation succeeded |
| Mongo persistence/security | Focused identity, donor, lifecycle, outbox/audit/analytics/idempotency and auth tests | 20 passed, 0 failures/errors; includes persistent revocation, shared rate limiting, geospatial discovery and lifecycle persistence |
| Backend regression | `.\mvnw.cmd test` after the dedicated dispatch-unit and outbox seed changes | **154 passed, 0 failures/errors/skips** |
| Focused Mongo/API integration | `.\mvnw.cmd -Dtest=MongoNotificationAuditAnalyticsIdempotencyIntegrationTest,SchemaAndApiIntegrationTest test` | **22 passed, 0 failures/errors/skips** |
| Seed regression repair | Full suite initially exposed exhausted available units; added a dedicated demo dispatch unit | Included in the passing 154-test rerun |
| Frontend | Existing 57-unit-test/typecheck/build result plus rebuilt Compose image | Passed; live SPA `/healthz` and root returned HTTP 200 |
| Browser E2E | `VITE_API_PROXY_TARGET=http://127.0.0.1:18080 npm run test:e2e` against the Mongo-backed API | 46 passed across Chrome and Edge, 0 failed |
| Compose build | `docker compose ... up -d --build` | Passed after normalizing the CRLF Maven wrapper in the Linux Docker build |
| Git hygiene | `git diff --check` | Passed; line-ending warnings remain |

The full backend suite now passes after the seed-fixture repair. E2E covers public pages, authenticated dashboards, filters, donor and
donation workspaces, notification transport, accessibility and responsive
states; the full interactive donation-to-delivery workflow, Mongo backup/restore,
schema validators, and complete SQL/JPA dependency removal remain outstanding.
No production-readiness or complete-migration claim is made.

## Historical verification — 27 November 2026 (superseded)

The results below cover the earlier uncommitted cinematic redesign increment.
They are retained as history and are not the current MongoDB cutover evidence.
Existing unrelated edits, including `LAB-WORK/`, are outside test scope.

| Area | Command / evidence | Result |
| --- | --- | --- |
| Backend | `.\mvnw.cmd -B -ntp test` from `project/backend` | **BUILD SUCCESS; 135 tests run, 0 failures, 0 errors, 8 skipped.** The skips are 4 `PostgresAuditSearchTest` and 4 `PostgresIdempotencyConcurrencyTest` cases, both `@Testcontainers(disabledWithoutDocker = true)`; the Docker daemon was unavailable. Earlier Docker-backed PostgreSQL evidence is historical. |
| Frontend typecheck | `npm run typecheck` from `project/frontend` | Passed. |
| Frontend unit tests | `npm test` from `project/frontend` | **54 tests in 11 files passed.** Includes API/error contract, refresh single-flight, organization scope, route guards, cache invalidation, form rules, 64-pair RBC matrix and exact note, brand/layout keyboard behaviour, and registration validation. |
| Frontend production build | `npm run build` | Passed; Vite transformed **2,297 modules**. |
| Dependency audit | `npm audit --audit-level=high` | **0 vulnerabilities.** |
| Full browser E2E | `$env:VITE_API_PROXY_TARGET='http://127.0.0.1:18080'; npx playwright test` | **46 passed**, 0 failed, 0 flaky, 0 skipped; 23 specs × Chrome/Edge. Covers authenticated dashboard/filtering, bounded donor search, paged donor profiles, donation options, mobile dialog focus/Escape, overflow, STOMP + REST polling, landing story, keyboard/breakpoints, forced colors, reduced motion, dev kit, axe public pages, and failed resources. |
| Axe accessibility | `npx playwright test e2e/public-landing-accessibility.spec.ts e2e/public-forms-accessibility.spec.ts` | **Zero axe WCAG A/AA violations** on `/`, `/login`, and `/register` in both Chrome and Edge. |
| Local API stack | Local H2 dev server on port `18080` | Flyway `V1`–`V6` applied; seeded 2 organizations, 22 users, 17 donors, 9 blood units and 1 request; `GET /actuator/health` returned HTTP 200 `UP`. |
| Git hygiene | `git diff --check` | No whitespace errors; normal LF/CRLF warnings only. |

The browser result JSON is [PLAYWRIGHT_RESULTS.json](../evidence/PLAYWRIGHT_RESULTS.json).
Breakpoint screenshots are in [`../evidence/screenshots/`](../evidence/screenshots/),
including `lifeline-landing-360.png`, `-390.png`, `-768.png`, `-1024.png`,
`-1280.png`, and `-1536.png`. Axe checks cover the three public pages only;
they are not a full WCAG conformance or screen-reader audit. Browser timing and
DOM checks are not Lighthouse or field Web Vitals. No penetration test, load
test, production routing-provider test, clinical validation, FHIR mapping, or
formal WCAG conformance audit was run.

A follow-up live-browser probe exercised all six seeded accounts against the
production `vite preview` build. It found and fixed a donor-only blank page:
`/api/v1/donors` returns a paged `PageResponse`, but the dashboard treated it as
an array before calling `.find()`. The dashboard now reads `content`; the
unscoped admin dashboard no longer requests organization-scoped donation data;
and sockjs-client's deprecated `unload` registration is remapped to `pagehide`
during import. The final six-account probe reported zero page errors, zero
console errors, and zero HTTP responses at or above 400. The donor regression
spec is included in the 46 executions above.

## Historical verification — 25 November 2026 (superseded)

The table below is retained as a dated record and must not be read as the
current gate result.

### Original 25 November record

Branch `feature/lifelink-bloodstream-experience`; test baseline was
`5cf42191683adeebc9ca493c81b5d26254fcb3b3`. These historical results recorded the local
verification run; publication status is recorded in the final implementation
report. Existing unrelated edits, including `LAB-WORK/`, are outside test scope.

| Area | Command / evidence | Result |
| --- | --- | --- |
| Backend | Cached Maven 3.9.11 direct invocation: `mvn -B -ntp -Dmaven.repo.local=C:\\Users\\karka\\.m2\\repository test` from `project/backend` | **135 tests passed; 0 failures, 0 errors, 0 skipped.** Includes PostgreSQL 16 Testcontainers migration, donor paging, analytics aggregates, nearby-search privacy and tenant tests, concurrency and idempotency tests. |
| Frontend unit tests | `npm.cmd test` from `project/frontend` | **48 tests across 9 files passed.** |
| Frontend production build/typecheck | `npm.cmd run build` | Passed; Vite transformed 2,280 modules. Analytics split chunk: 435.62 kB raw / 125.49 kB gzip. |
| Browser E2E | `$env:VITE_API_PROXY_TARGET='http://127.0.0.1:18182'; npm.cmd run test:e2e` | **24 passed** across Chrome and Edge, including bounded donor search, donations with paged donor options, balanced metrics, desktop/mobile overflow, authenticated STOMP, landing flow, keyboard skip link and reduced motion. |
| Migration and nearby API | `PostgresAuditSearchTest` in the full Maven run | PostgreSQL 16 applied Flyway V1–V6; seeded nearby donor API returned a privacy-limited result; cross-organization request was denied. |
| Git hygiene | `git diff --check` | Passed; no whitespace errors. A line-ending warning remains for the root README. |

The browser result JSON is [PLAYWRIGHT_RESULTS.json](../evidence/PLAYWRIGHT_RESULTS.json).
The custom route capture inspected 61 desktop, tablet, mobile and reduced-motion
states; its summary and samples are in [FINAL_BROWSER_AUDIT.json](../evidence/FINAL_BROWSER_AUDIT.json),
[ACCESSIBILITY_EVIDENCE.json](../evidence/ACCESSIBILITY_EVIDENCE.json), and
[PERFORMANCE_EVIDENCE.json](../evidence/PERFORMANCE_EVIDENCE.json). The final
capture recorded no overflow, missing expected headings or failed HTTP responses.
It did record a 404 resource warning and Chromium unload-policy console notices.

At that time, the custom DOM checks were not a full axe-core or screen-reader
audit; browser timing samples were not Lighthouse or field Web Vitals. No
penetration test, load test, production routing-provider test, or formal WCAG
conformance audit was run. The older verification snapshots below are retained
for context.

**Superseded snapshot from before donor discovery.** Branch:
`feature/lifelink-bloodstream-experience`, base HEAD
`59401d45e511183ede59e7d55073f07e2cf5eacd`. Changes are **uncommitted**;
**nothing was pushed or merged**. Current scope is `project/` plus the root
`README.md`; `LAB-WORK/` and Git history are preserved. The older Phase 2
figures below are explicitly historical.

**Status legend:** **V** Verified (command executed / probe recorded) ·
**I** Implemented but not runtime-verified · **N** Not implemented ·
**B** Blocked by environment or edit scope. These are local/demo results;
**no production-readiness claim** is made.

## Current verification (2026-11-24)

| Area | Exact command / source | Status | Recorded result |
| --- | --- | --- | --- |
| Backend full suite (from `project/backend`) | `.\mvnw.cmd test` | V | **119 tests, 0 failures, 0 errors, 0 skipped** across **28 Surefire XML reports**. Includes Testcontainers PostgreSQL 16 concurrency, the new lifecycle/validation regressions, and Flyway `V1`–`V5` with Hibernate `ddl-auto=validate`. |
| Frontend typecheck | `npm run typecheck` | V | Passed; no TypeScript errors. |
| Frontend unit tests | `npm test -- --run` | V | **39 tests in 7 files**, all pass. |
| Tenancy scope regression | `organization.test.ts` → `resolveOrganizationScope` | V | A valid stored scope is restored; invalid/null stored scopes resolve to `null` with no first-membership fallback. |
| Frontend production build | `npm run build` | V | Vite production build passed. |
| Dependency audit | `npm audit --audit-level=high` | V | **0** high/critical vulnerabilities. |
| Browser E2E | `VITE_API_PROXY_TARGET=http://127.0.0.1:18080 npm run test:e2e` with `workers: 2` | V | **18 passed** on Chrome and Edge (9 specs × 2 projects), 0 failures, 0 flaky, 0 skipped. [PLAYWRIGHT_RESULTS.json](../evidence/PLAYWRIGHT_RESULTS.json) |
| Browser STOMP | Authenticated browser capture against the live stack | V | CONNECT frame with bearer token, SUBSCRIBE to `/user/queue/notifications`, and CONNECTED frame observed. [BROWSER_STOMP_RESULT.json](../evidence/BROWSER_STOMP_RESULT.json) |
| DOM / responsive evidence | Playwright browser probes | V | Landing and Analytics desktop/mobile `documentScrollWidth` equals viewport; reduced-motion SMIL `animateMotion` count is `0`; Analytics chart-table wrappers use `overflow-x: auto`. [AFTER_BROWSER_AUDIT.json](../evidence/AFTER_BROWSER_AUDIT.json) |
| Health probes | Direct HTTP probes to the already-running Compose stack | V | Backend `/actuator/health` HTTP 200 `{"status":"UP","groups":["liveness","readiness"]}`; frontend `/healthz` HTTP 200 `ok`. |
| Flyway status | Direct database query | V | `V1`–`V5` all `success = t`. |
| Corrected abstract PDF | `project/docs/abstract/LifeLink_Project_Abstract.pdf`, validated by [ABSTRACT_PDF_VALIDATION.json](../evidence/ABSTRACT_PDF_VALIDATION.json) and [ABSTRACT_PDF_TEXT.txt](../evidence/ABSTRACT_PDF_TEXT.txt) | V | **4 pages**, original 9-section submission-form layout, monochrome text, preserved line art/table drawings, **187-word** abstract (limit 250), no replacement/null characters, no instructional prompt text, accurate Java/Spring Boot/React/TypeScript/PostgreSQL phrases, current 119/39/18 evidence, and preserved original form/verification PDF. All automated checks passed. |

The focused browser STOMP capture reports `notificationRestPollRequests: 0`.
The Playwright suite separately asserts REST polling requests exist; do not
infer continuous polling from the standalone capture alone. A Maven full run
may emit a late Testcontainers shutdown scheduler connection error after the
tests pass; successful runs still ended with `BUILD SUCCESS`.

The Word COM export of the corrected DOCX hung and was terminated before
producing a PDF, so the final PDF was edited from the supplied verification PDF
with PyMuPDF. Only text content and its line alignment were changed; the
original fonts, tables, line art, page geometry, and black text colour were
preserved. It is not a byte-for-byte Word export of the DOCX. Manual visual
inspection was unavailable; the PDF checks use text extraction, page count,
monochrome text spans, drawing counts, and section enumeration. Administrative
fields reproduced from the submitted form still require human confirmation.

Current backend test classes (28 Surefire reports): `audit/PostgresAuditSearchTest`;
`allocation/CompatibilitySpecificationSelectionTest`;
`analytics/AnalyticsServiceTenantScopeTest`;
`concurrency/ConcurrencyExceptionMappingTest` and
`concurrency/PostgresIdempotencyConcurrencyTest`;
`dispatch/DispatchLockOrderTest` and `dispatch/DispatchLifecycleRegressionTest`;
`domain/BloodUnitTest` and `domain/EmergencyRequestTest`;
`emergency/EmergencyCancelLockOrderTest` and
`emergency/EmergencyLifecycleRegressionTest`;
`identity/AuthControllerLogoutTest`, `identity/AuthRateLimitFilterTest`,
`identity/AuthServiceSecurityTest`, `identity/ControllerValidationTest`,
`identity/JwtAuthenticationFilterTest`, `identity/JwtServiceTest`,
`identity/PasswordValidationTest`, `identity/TenantAccessServiceTest`, and
`identity/UserServiceScopingTest`;
`integration/SchemaAndApiIntegrationTest`;
`inventory/InventoryDefaultLowStockTest` and `inventory/InventoryRegressionTest`;
`notification/OutboxRetryTerminationTest` and
`notification/StompAuthenticationInterceptorTest`;
`organization/OrganizationPaginationTest`;
`security/TenantBoundaryRegressionTest`; and
`validation/NullReasonAndPriorityValidationTest`.

Current frontend test files are `src/lib/api.test.ts`,
`src/lib/organization.test.ts`, `src/lib/queryCache.test.ts`,
`src/lib/routeGuard.test.ts`, `src/components/brand/brand.test.tsx`,
`src/components/layout/layout-keyboard.test.tsx`, and
`src/components/ui/components.test.tsx`.

---

## Historical Phase 2 record (2026-11-23; superseded)

Everything from this point through the end of this file preserves the earlier
Phase 2 evidence and counts. Do not read those figures as current status.

## 1. Results at a glance

| Area | Exact command / source | Status | Recorded result |
| --- | --- | --- | --- |
| Backend full suite (from `project/backend`) | `.\mvnw.cmd test -q` | V | **93 tests, 0 failures, 0 errors, 0 skipped** across **17 Surefire XML reports** (one per test class). Includes Testcontainers PostgreSQL 16 concurrency tests and Flyway `V1`–`V5` with Hibernate `ddl-auto=validate`. |
| Focused backend regressions | Focused Maven runs of `AuthServiceSecurityTest`, `UserServiceScopingTest`, `AnalyticsServiceTenantScopeTest`, `ControllerValidationTest` (`-Dtest=<Class>`) | V | All four classes pass. |
| Frontend typecheck (from `project/frontend`) | `npm run typecheck` | V | Passed; no TypeScript errors. |
| Frontend unit tests | `npm test -- --run` | V | **33 tests in 6 files**, all pass. |
| Frontend production build | `npm run build` | V | Vite 7.3.8 production build succeeded from the final tree. |
| Dependency audit | `npm audit --audit-level=low` | V | **0 vulnerabilities**. |
| Browser E2E | `VITE_API_PROXY_TARGET=http://127.0.0.1:18080 npm run test:e2e` | V | **6 passed in 14.4 s**, Chrome and Edge (3 specs × 2 projects), retries 0, flaky 0. [PLAYWRIGHT_RESULTS.json](../evidence/PLAYWRIGHT_RESULTS.json) |
| Live STOMP smoke | `npm run test:stomp` against the Compose frontend proxy (`http://127.0.0.1:15173`) | V | Login ok, SockJS info ok, websocket transport ok, authenticated `CONNECTED`, personal queue `SUBSCRIBE` accepted, notification `MESSAGE` delivered. [STOMP_SMOKE_RESULT.json](../evidence/STOMP_SMOKE_RESULT.json) |
| Docker Compose stack | `docker compose -f project/docker/docker-compose.yml up -d --build` | V | Services healthy; probes in §2. [COMPOSE_VERIFICATION.json](../evidence/COMPOSE_VERIFICATION.json) |
| GitHub Actions execution | — | B | Root `.github/workflows` is outside the permitted edit scope; `project/deployment/github-actions.yml` is a template, not installed or run. |

## 2. Compose / live-stack detail (V)

| Probe | Observed result |
| --- | --- |
| Backend health | `GET /actuator/health` → HTTP 200 `{"status":"UP","groups":["liveness","readiness"]}` |
| Frontend health | `GET /healthz` → HTTP 200 |
| SPA root | HTTP 200 |
| Login through nginx proxy | HTTP 200 |
| Flyway (queried with `docker compose exec`) | V1 core schema, V2 operational schema, V3 dispatch idempotency, V4 integrity and idempotency, V5 persistent token version — all `success=t` |
| Seed counts | `organizations=2`, `users=6`, `blood_units=9` |

Standalone `psql` and `make` are absent on the host; PostgreSQL was queried via
`docker compose exec`. Raw observations:
[COMPOSE_VERIFICATION.json](../evidence/COMPOSE_VERIFICATION.json).

## 3. Backend detail (V)

17 test classes produced 17 Surefire XML reports:

| Package | Test classes |
| --- | --- |
| `domain` | `BloodUnitTest`, `EmergencyRequestTest` |
| `identity` | `AuthControllerLogoutTest`, `AuthRateLimitFilterTest`, `AuthServiceSecurityTest`, `ControllerValidationTest`, `JwtAuthenticationFilterTest`, `JwtServiceTest`, `PasswordValidationTest`, `TenantAccessServiceTest`, `UserServiceScopingTest` |
| `concurrency` | `ConcurrencyExceptionMappingTest`, `PostgresIdempotencyConcurrencyTest` (Testcontainers PostgreSQL 16, 4 tests) |
| `analytics` | `AnalyticsServiceTenantScopeTest` |
| `notification` | `StompAuthenticationInterceptorTest` |
| `security` | `TenantBoundaryRegressionTest` |
| `integration` | `SchemaAndApiIntegrationTest` (18 ordered cases) |

What the full run verifies:

- Full Spring context starts; `/actuator/health` is `UP`; unauthenticated
  protected requests return `401 AUTHENTICATION_REQUIRED`; malformed bearer
  tokens return `401 TOKEN_INVALID` with a correlation ID.
- Seed login succeeds; bad credentials return `401 AUTHENTICATION_FAILED`.
- Refresh tokens rotate; replay revokes the token family; disabled accounts
  cannot use existing access or refresh tokens.
- Authorization failures map to `UNAUTHORIZED_OPERATION` /
  `TENANT_ACCESS_DENIED`; donor PII, consents, appointments, and donation lists
  are not exposed across organizations; global roles are not mutated by
  membership changes.
- Allocation confirms exactly `quantity` compatible units from authorized
  supplier organizations; cross-tenant allocation and mismatched component /
  blood-group / unit-count inputs are rejected.
- Workflow reaches `FULFILLED` / `DELIVERED`; allocation, reservation, and
  dispatch idempotency replays return the original resources, while divergent
  payloads and missing keys are rejected; dispatch is assigned to the supplying
  organization; active reservation slots are ordered deterministically.
- Two simultaneous confirmations with one key create one reservation; PostgreSQL
  16 contention is exercised by Testcontainers; lock/integrity races map to
  `409 CONCURRENCY_CONFLICT`.
- Tenant headers are validated; idempotency keys are capped at 120 characters;
  JWT `iss`/`aud` are checked and `JWT_SECRET` fails fast outside test profiles.
- Analytics reads use the validated `X-Organization-Id`; platform admins may omit
  it for the global view.
- STOMP bearer authentication, own-queue `SUBSCRIBE` restriction, and rejection
  of `SEND` frames (no `@MessageMapping` handlers) are covered at interceptor
  level; the live broker path is covered by the STOMP smoke probe in §1.

### Phase F audit-fix closure

| ID | Severity | Finding | Fix / evidence | Status |
| --- | --- | --- | --- | --- |
| F-01 | High | Token revocation reversible after lock/disable then re-enable | V5 adds persistent monotonic `users.token_version`; per-request principal rejects stale versions; status/credential transitions bump it permanently. `AuthServiceSecurityTest`, V5 migration, full suite | V |
| F-02 | Medium | Analytics ignored tenant scope | `AnalyticsService` uses validated `TenantAccessService` organization; platform admins may omit header for global view. `AnalyticsServiceTenantScopeTest` | V |
| F-03 | Medium | Stale docs / evidence | These four owned files reconciled to the final Phase 2 evidence | V (docs) |
| F-04 | Medium | Process-local logout revocation undocumented | `AuthService.revokeAccessToken` documents its in-memory scope; caveat recorded in [`KNOWN_LIMITATIONS.md`](KNOWN_LIMITATIONS.md) | V (docs) |
| F-05 | Low | Unbounded idempotency-key length | `@Size(max = 120)` on controllers/DTOs plus `IdempotencyKeys.MAX_LENGTH`; `ControllerValidationTest` | V |
| F-06 | Medium | E2E / STOMP evidence gaps | Persisted JSON reports linked in §1 | V |

The historical Phase 2 second review returned **`PASS WITH RESIDUALS`** with no
new critical, high, or medium finding; all six Phase F findings were resolved at
that time. It approved that tree only as a local-development / supervised-demo
release, not as production-ready. Current reconciliation is in
[`../reviews/CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md`](../reviews/CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md). See
[`../reviews/PHASE_2_SECOND_REVIEW.md`](../reviews/PHASE_2_SECOND_REVIEW.md).
The earlier review record is
[`../reviews/FINAL_INDEPENDENT_REVIEW.md`](../reviews/FINAL_INDEPENDENT_REVIEW.md)
and the Phase 2 baseline is
[`../reviews/PHASE_2_GAP_ANALYSIS.md`](../reviews/PHASE_2_GAP_ANALYSIS.md).

## 4. Frontend detail (V)

Six Vitest files (33 tests): `src/lib/api.test.ts`,
`src/lib/routeGuard.test.ts`, `src/lib/organization.test.ts`,
`src/lib/queryCache.test.ts`, `src/components/ui/components.test.tsx`, and
`src/components/layout/layout-keyboard.test.tsx`. Coverage includes typed API
errors, idempotency headers, refreshed-401 single-flight, route guards,
organization switching, query-cache invalidation, UI states, and keyboard
accessibility. Playwright specs in `e2e/app.spec.ts` cover unauthenticated
redirect, live dashboard data with status-filter refetch, and mobile dialog
focus/Escape behaviour on both browsers.

## 5. Environment

| Component | Version observed |
| --- | --- |
| Host JDK | Java 25 |
| Bytecode / container target | Java 21 |
| Spring Boot | 3.5.16 |
| Maven Wrapper | 3.9.11 |
| Node.js | v24.19.0 |
| npm | 11.17.0 |
| Docker CLI / Compose | 29.7.2 / v5.4.0 |
| Browsers | Chrome and Edge installed (Playwright 1.65.1) |
| GitHub CLI | 2.97.0 present (no Actions run) |
| Host gaps | standalone `psql` and `make` absent |

## 6. Historical context (superseded, kept for provenance)

The Phase 1 baseline recorded 26 backend tests in 4 classes, 18 frontend tests
in 3 files, V1–V3 migrations, a successful production build, and `npm audit`
with 0 vulnerabilities. Those figures predate V4/V5 and the current suite; they
are superseded by §1 and are **not** the current status. Earlier defect batches
(JPA `public_id`, `PasswordEncoder` circular dependency, Redis health indicator,
lazy proxy dereference, non-committing replay revocation, idempotency race,
`APPROVED` replay) and the Phase 1 independent-review fixes (cross-tenant
scoping, compatibility checks, disabled-token handling, STOMP interception,
donor IDOR, membership/global-role separation, dispatch idempotency, JWT
issuer/audience, stale `PROCESSING` outbox retry, role fallback, API contract,
Makefile targets) remain fixed and are exercised by the current 119-test run.

## 7. Not claimed in this record

## 8. Final stabilization rerun — 2026-12-12

| Gate | Result |
| --- | --- |
| Frontend Vitest (`npm test -- --reporter=dot --maxWorkers=1`) | 59 passed, 0 failed, 14 files. |
| Previously timing-sensitive dispatch/reservation/request list tests | 3 passed in the affected-file run; dispatch/reservation passed twice in a repeated run. Search input now emits a deterministic change event while retaining server-query assertions. |
| Frontend TypeScript | `npm run typecheck` passed. |
| Frontend production build | `npm run build` passed; largest raw emitted chunk remains `AnalyticsBarChart` at 426.34 KB (122.88 KB gzip). |
| Docker-independent Maven suite | 123 passed, 0 failed, 0 skipped with Testcontainers/Postgres/integration class patterns excluded; executed using Java 25, so it does not replace Java 21 verification. |
| Java 21 targeted backend verification | 15 passed, 0 failed, 0 skipped across `MongoDonorToDeliveryApiIntegrationTest`, `AuthServiceSecurityTest`, and `UserServiceScopingTest`, using the isolated local MongoDB 7.0.50 replica set. |
| Trivy filesystem scan | Trivy 0.77.0; vulnerability database downloaded; filesystem vulnerability, misconfiguration and secret scan completed on repository files with `.freebuff` excluded; no findings. Scan JSON retained in ignored `.freebuff`. |
| Docker/Testcontainers | Blocked: Docker Desktop processes are present and `desktop-linux` is selected, but `docker version`/daemon requests hang on the named-pipe connection. No Docker restart was attempted because it could disrupt unrelated active containers. Docker-dependent Maven tests and image scans remain unverified. |
| Lighthouse | Mobile landing score 65, accessibility 98, LCP 0.9 s, CLS 0, TBT 8.91 s, on the loaded local Windows host. The target score was not met; do not treat the TBT as a stable product baseline without a controlled run. |

The authentication transaction fix and isolated Mongo backup/restore results
remain as recorded above. Docker image builds, complete Testcontainers suite,
backend suite on Java 21, image security scans, and current-commit CI remain
release blockers.

## 9. Not claimed in this record

| Status | Items |
| --- | --- |
| I | Cross-tab refresh coordination; multi-instance session revocation; production-scale runtime behaviour |
| N | MFA, breach-password screening, audit retention/tamper evidence, shared rate-limit and jti denylist store, external email/SMS delivery, load/soak/penetration/backup-restore testing, production secrets/TLS/image pinning |
| B | GitHub Actions execution (root `.github/workflows` outside edit scope) |

Historical review records preserve their original counts and verdicts with
dated supersession notes. For current status, treat the **Current verification**
section above,
[`../reviews/CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md`](../reviews/CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md),
and the linked JSON evidence as authoritative.

## 10. Follow-up after Docker WSL recovery — 2026-12-12

This section supersedes the Docker-blocked and partial Java 21 results in §8.
Docker Desktop became reachable after Ubuntu WSL was stopped; no Docker restart,
container recreation, or database-volume operation was performed.

| Gate | Result |
| --- | --- |
| Docker daemon | Passed read-only check: Docker Desktop 4.101.0, Engine 29.10.1, `desktop-linux` context. Ubuntu WSL was stopped; `docker-desktop` remained running. Existing LifeLink app and MongoDB containers were healthy and left untouched. |
| Java 21 complete Maven suite | `project/backend: .\\mvnw.cmd -B -ntp verify` — 177 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS. Includes MongoDB and PostgreSQL Testcontainers tests. |
| Mongo transaction infrastructure rerun | `-Dtest=MongoTransactionInfrastructureTest` — 8 passed, 0 failures/errors/skips. The earlier replica-set initialization failure did not recur. |
| Frontend suite | `npm test -- --reporter=dot --maxWorkers=1` — 59 tests passed across 14 files; 0 failures. |
| Frontend typecheck | `npm run typecheck` — passed. |
| Frontend production build | `npm run build` — passed; 2745 modules transformed. Largest output remains `AnalyticsBarChart` at 426.34 KB raw / 122.88 KB gzip. |
| Docker frontend image | Built from `project/frontend/Dockerfile` as `lifelink/frontend:release-check`; final image ID `sha256:6562532ebbf131b78166ad8fb52d5108ec9b70f7f321bb7e78de21d339174f29`, 109,196,665 bytes, runtime user `nginx`. Includes security response headers and same-origin CSP. |
| Docker backend image | Built from `project/backend/Dockerfile` as `lifelink/backend:release-check`; image ID `sha256:149a4f224dccb00e990d8d6ae4475d4d83a7f5673b4b0ee46d27362e180dc061`, 462,007,475 bytes, runtime user `app`. |
| Docker frontend runtime smoke | In the existing Compose network, image health became healthy; `/`, `/login`, `/dashboard`, `/healthz`, and all six index assets returned HTTP 200. Served index SHA-256 matched local `dist/index.html`. CSP, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, and `Permissions-Policy` were present. The isolated smoke container was stopped and auto-removed; no volume was mounted. |
| Frontend image Playwright | `npx playwright test e2e/landing.spec.ts --project=chrome --workers=1` against the release image — 5 passed, 0 failed. Covered desktop/mobile landing, reduced motion, route changes/no transition overlays, and keyboard skip link. |
| Trivy frontend image scan | Trivy 0.77.0, refreshed vulnerability DB; final image scan completed with 0 vulnerabilities, 0 misconfigurations, 0 secrets. JSON evidence retained in ignored `.freebuff/trivy-frontend-release-check.json`. |
| Trivy backend image scan | Trivy 0.77.0, OS and Java DB available; 0 vulnerabilities, 0 misconfigurations, 0 secrets. JSON evidence retained in ignored `.freebuff/trivy-backend-release-check.json`. |
| Trivy final source scan | Trivy 0.77.0; `.freebuff` excluded; 0 vulnerabilities, 0 misconfigurations, 0 secrets. JSON evidence retained in ignored `.freebuff/trivy-filesystem-final.json`. |
| Backend image runtime | Ran as non-root `app` against a disposable MongoDB 7.0.50 replica set without a volume. `/actuator/health/liveness` and `/actuator/health/readiness` both returned HTTP 200 with status UP. The active backend and MongoDB containers were left unchanged. |
| Release image-to-image smoke | On an isolated temporary network, the release frontend proxied `GET /api/v1/auth/me` to the release backend; it returned the expected HTTP 401 `AUTHENTICATION_REQUIRED` without credentials. CSP was also present on the proxied API response. MongoDB, backend, and frontend used no volumes and were stopped/auto-removed with the temporary network. Docker's predefined network pools were exhausted, so the isolated test used explicit subnet `10.253.88.0/24`; the temporary network was removed. |
| Lighthouse mobile landing | Lighthouse 13.8.0, production preview, mobile simulated throttling, 3 sequential runs: performance 71/68/70 (median 70); LCP 1328/944/1640 ms; FCP 1328/944/1640 ms; TBT 2256/4023/1939 ms; CLS 0/0/0; accessibility 98/98/98. INP was not reported for this static lab run. The 90 score target and TBT remain unmet. Traces and raw JSON are in ignored `.freebuff/lighthouse-mobile-{1,2,3}*`. The largest long task was 2177 ms and unattributable; script evaluation totaled about 488 ms, with top attributed tasks in React (224 ms) and the app bundle (215 ms). The lazy analytics chart was not loaded on landing, so no speculative chart rewrite was made. |
| Container recreation | The running `:dev` frontend/backend and database were not replaced. Only a temporary frontend release-image smoke container was started on the existing Compose network, verified, stopped, and auto-removed. |
| GitHub CI at local snapshot | The local run had not yet been pushed when this row was written. Superseded by the current hosted CI update at the end of this document. |

## Final local stabilization addendum — 12 December 2026

- After adding a 100,000-row maximum offset guard to emergency request,
  reservation, and dispatch listings, Java 21 `project/backend: .\mvnw.cmd -B
  -ntp verify` completed in 4:06: **177 tests, 0 failures, 0 errors, 0
  skipped**. MongoDB and PostgreSQL Testcontainers tests ran. The three list
  test classes also passed a targeted 8-test run.
- Rebuilt `lifelink/backend:release-check` from `project/backend/Dockerfile`.
  Image ID: `sha256:f73f06fce273e0eafaca7ea86beafbfd7edcf82019250a1693562938ca108e96`
  (462,011,725 bytes). Re-tagged it as local `lifelink/backend:dev` and
  recreated only the LifeLink backend service. The frontend and existing
  MongoDB/PostgreSQL containers and volumes were preserved.
- Trivy 0.77.0 image scans against vulnerability DB snapshot updated
  2026-12-12 07:06 UTC found 0 vulnerabilities in the backend image and 0 in
  the frontend image. The image report displayed secrets and misconfiguration
  as not scanned; the separate repository filesystem scan (excluding
  `.freebuff`) reported 0 vulnerabilities, 0 misconfigurations, and 0 secrets.
  Current CycloneDX SBOMs were generated under ignored
  `.freebuff/current-release-20261212/`.
- Local Docker smoke after backend recreation: frontend `/` returned HTTP 200;
  backend liveness/readiness returned HTTP 200 (warm 20/27 ms and 10 ms); the
  frontend same-origin `/api/v1/auth/me` proxy returned the expected HTTP 401.
  The documented local seeded administrator login returned HTTP 200 through
  the same-origin proxy. These checks do not replace a new authenticated
  browser journey against the preserved local database.
- `npm audit --audit-level=high` found 0 vulnerabilities. Existing 59/59
  frontend tests, typecheck/build, 50/50 Chrome/Edge Playwright tests, and
  92/92 authenticated route axe scans remain the latest UI evidence; no
  frontend source changed after those runs.
- Lighthouse target remains unmet (three prior controlled mobile runs: 71, 68,
  70; median 70). Current-commit hosted CI is unavailable for the uncommitted
  tree. No push or merge was performed.

The full Java 21 suite, frontend image runtime, frontend browser smoke, and both
image scans are verified. Staging/production readiness remains open pending a
backend-image run against a disposable MongoDB environment, broader
authenticated-route accessibility evidence, performance improvement, a
current-commit CI run, and the external infrastructure, privacy, clinical, and
legal reviews documented above.

## Release-image browser authentication journey — 2026-12-12

The source-built frontend and backend release images were run with a disposable
MongoDB 7.0.50 replica set and no mounted volumes. Chrome completed this real
browser flow successfully:

`Register -> dashboard -> reload (refresh session) -> logout -> login -> dashboard`

The synthetic donor registration and subsequent login used the real API through
the Nginx same-origin proxy. Refresh-token persistence was verified, and the
journey recorded no browser console or page errors. Temporary containers and
their explicitly subnetted network were removed afterward; active project
containers and database volumes were not changed.

An initial run returned HTTP 403 because the disposable test stack omitted
`CORS_ALLOWED_ORIGINS` for its temporary browser origin. The repository Compose
configuration already supplies the frontend origins. Supplying the equivalent
origin to the isolated test backend made the journey pass; no application
source change was needed. The 403 was a test-environment configuration error,
not a verified product defect.

## Hosted CI verification — 12 December 2026

The verified source was pushed to `main` at
`9aeef349b32aa0c4b2821a33444cc819e57d78f6`. [LifeLink CI run #22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689)
completed successfully with five of five jobs passing: Java 21 backend tests,
Node 24 frontend checks, MongoDB-backed Chromium browser verification, Trivy
filesystem scanning, and container image build/scan with CycloneDX SBOM
publication. Reports and SBOMs were published as workflow artifacts. This
supersedes the earlier local-snapshot statement that hosted CI had not run; it
does not change the Lighthouse, manual accessibility, deployment, privacy,
legal, or clinical limitations recorded above.

The full Playwright suite was also rerun against a separate disposable,
seeded MongoDB-backed backend with the frontend development server proxying to
that backend. `npm run test:e2e -- --workers=1` completed **50/50 tests** across
Chrome and Edge (25 per browser), with zero failures or skips. Coverage included
authenticated admin/bank/donor dashboards, search and filters, donation donor
options, responsive navigation, authenticated STOMP connection, public route
behavior, reduced motion, keyboard access, responsive breakpoints, and axe
scans of the landing, login, and registration pages. This does not constitute
an axe audit of every authenticated route or a complete accessibility
conformance claim.

An additional authenticated-route axe audit used the five seeded roles
(platform admin, blood bank admin, hospital admin, medical staff, donor) and
the routes assigned to those roles: 46 role/route combinations in Chrome and
the same 46 in Edge. All 92 scans completed with zero axe WCAG A/AA violations.
The audit used the Vite dev server against the disposable seeded MongoDB
backend; it is local evidence, not a substitute for manual assistive-technology
testing. The temporary scan spec was removed after the run.

## Current Java 21 workflow-equivalent verification — 2026-12-12

The shell's `JAVA_HOME` pointed to Java 25 even though `java` resolved to Java
21, so Maven was explicitly run with the installed Temurin Java 21 path for
this check. `project/backend: .\mvnw.cmd -B -ntp verify` reported Maven 3.9.11,
Java 21.0.13.1, **177 tests, 0 failures, 0 errors, 0 skipped**, and `BUILD SUCCESS`
in 4:06. This includes Maven's verification lifecycle and packaged
backend JAR, and supersedes the earlier `mvn test`-only result for this working
tree.
