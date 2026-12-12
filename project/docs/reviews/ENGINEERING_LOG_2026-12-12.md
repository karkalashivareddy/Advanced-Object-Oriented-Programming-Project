# LifeLink Engineering Log — 12 December 2026

## Initial state

- Repository: `karkalashivareddy/Advanced-Object-Oriented-Programming-Project`
- Working branch: `release/lifelink-readiness-2026-12`
- Local `HEAD`: `54bfd4123d42a6a0518bcd62e96765770eeb8f14`
- Remote PR #2: open against `main`, head `54bfd4123d42a6a0518bcd62e96765770eeb8f14`; the displayed CI checks were from 11 December and predate this working tree.
- Changes were already present in the shared working tree before this log entry. They were preserved and not reset, committed, pushed, or merged.

## Implemented in the current working tree

- Replaced unbounded emergency-request, reservation, dispatch, and user listings with bounded database-side pagination, filters, safe sort choices, and adapter-level tests.
- User-list queries now also validate sort fields, search length, and maximum offset; focused user-scope/controller tests passed after this change.
- Removed the frontend red route-progress/wipe transition and the crimson top scroll-progress indicator; added route regression checks.
- Added server-pagination coverage for requests, reservations, and dispatch, and split large frontend vendor chunks.
- Added PowerShell MongoDB backup/restore scripts and a restore runbook. A disposable drill restored two synthetic records and expected indexes without using the existing LifeLink database volume.
- Isolated MongoDB 7 authentication probes exposed conflicts on the shared Mongo sequence counter. `MongoSequenceGenerator.next` now runs with `Propagation.NOT_SUPPORTED`, allocating surrogate IDs outside the caller transaction; bounded same-user and mixed-user probes then succeeded.
- Completed a separate clean restore verification and ran selected LifeLink API operations against the restored database with synthetic demo seeding disabled.
- Updated the current limitations register and recorded the current E2E failure separately while retaining the pre-existing Playwright JSON and tracked landing breakpoints.

## Commands and observed results

| Command or probe | Result |
| --- | --- |
| `.\mvnw.cmd -B verify` from `project/backend`, before final user-list bounds edit | Passed: 168 tests; 0 failures, 0 errors, 0 skipped. |
| `.\mvnw.cmd -B '-Dtest=UserServiceScopingTest,ControllerValidationTest' test` after final user-list bounds edit | Passed: 13 tests; 0 failures, 0 errors, 0 skipped. Full suite was not rerun after this last backend change. |
| `npm test -- --run` from `project/frontend` | Passed: 59 tests across 14 files. |
| `npm run typecheck` from `project/frontend` | Passed. |
| `npm run build` from `project/frontend` | Passed; route and vendor chunks emitted without the previous single-entry >500 KB warning. |
| Isolated MongoDB 7 authentication concurrency probe, before sequence-generator correction | Failed under concurrent synthetic logins: six same-user attempts returned 1 × HTTP 200 and 5 × HTTP 409; eight mixed-user attempts returned 1 × HTTP 200 and 7 × HTTP 409. MongoDB reported code 112 `TransientTransactionError`. |
| Isolated MongoDB 7 authentication concurrency probe, after `MongoSequenceGenerator.next` uses `Propagation.NOT_SUPPORTED` | Passed: six same-user attempts returned 6/6 HTTP 200; eight mixed-user attempts returned 8/8 HTTP 200. Slowest login was 2.68 s. After warm-up, liveness was 11–12 ms and readiness was 10–22 ms. These bounded local probes are not a production load test. |
| Initial shared-runtime `npm run test:e2e` | Failed in the unresponsive shared Docker runtime: 50 executions across Chrome and Edge; 40 passed, 10 failed in the login helper. See [`../evidence/PLAYWRIGHT_RUNTIME_FAILURES_2026-12-12.md`](../evidence/PLAYWRIGHT_RUNTIME_FAILURES_2026-12-12.md); the isolated rerun below supersedes it for current-suite browser results. |
| Fresh isolated-source `npm run test:e2e` after the sequence-generator correction | Passed: **50/50 executions across Chrome and Edge**, against isolated MongoDB 7 source. This is the current suite, not the complete donor-to-delivery browser lifecycle. |
| Backup/restore with MongoDB Tools 100.20.1 | Isolated MongoDB 7.0.50 source at `127.0.0.1:27030`; archive SHA-256 `3c46b51685e0148e0e84808f5d0fe0dc803a2d11f188c7934d343377be1dbb7f`. Restored to a separate clean MongoDB 7.0.50 replica set at `127.0.0.1:27031`, without overwrite: **185/185 documents, 24/24 collections, 67/67 indexes, zero differences**. |
| LifeLink API verification against restored MongoDB | Backend on `127.0.0.1:18102` with `SEED_DEMO_DATA=false`: synthetic login HTTP 200; inventory showed 10 units; analytics overview succeeded; bank inventory HTTP 200; hospital inventory HTTP 403; donor appointment POST/GET confirmed persisted `id=2`. No credentials or tokens recorded. |
| Earlier disposable MongoDB 7.0.50 restore drill | Passed for two synthetic documents and expected indexes; superseded by the full isolated restore and application workflow verification above. |
| `git diff --check` | Passed. |
| Dockerfile/Compose rebuild and frontend refresh | Dockerfile pulls stalled and the build was canceled before Compose container recreation. A later `docker cp` of the rebuilt `dist` to only `lifelink-frontend` succeeded; local/container `index.html` SHA-256 values matched. This live copy is not a reproducible Dockerfile-build result. |
| Docker public-route smoke | Chrome against `127.0.0.1:15173`: `/` and `/login` returned/loaded successfully; zero progress, wipe, scroll-progress, or route-transition elements; zero page errors. The static crimson LifeLink curve remains as brand artwork. |
| Docker authentication/runtime | Backend health returned HTTP 200 in 9.7 seconds. A real demo admin login received no API response or navigation within 45 seconds. Earlier MongoDB logs showed write conflicts and heartbeat timeouts; later Docker logs/stats commands again stalled. Other project containers were left untouched. |

## Release status

The working tree is uncommitted and unpushed. The current browser suite and
selected restored-database API operations passed in isolated environments, but
the full donor-to-delivery browser lifecycle, authenticated-route accessibility,
Lighthouse/Core Web Vitals, Dockerfile rebuild, current-commit CI, and production
operations gates remain open. Do not push or call the project release-ready
until these blockers are resolved.

## Follow-up after Docker WSL recovery — 2026-12-12

The user stopped Ubuntu WSL. Docker Desktop's Linux engine remained running,
and read-only diagnostics then succeeded: Docker Desktop 4.101.0 / Engine
29.10.1, context `desktop-linux`. The LifeLink frontend, backend, and MongoDB
containers were healthy. No Docker service restart, active container stop,
container recreation, or volume operation was performed.

| Command / verification | Result |
| --- | --- |
| Java 21 `project/backend: .\\mvnw.cmd -B -ntp test` | Passed: **175 tests, 0 failures, 0 errors, 0 skipped**. MongoDB replica-set integration and PostgreSQL Testcontainers tests ran. |
| Java 21 `-Dtest=MongoTransactionInfrastructureTest test` | Passed: 8/8 tests. Earlier replica-set initialization failure was transient and did not reproduce. |
| Frontend `npm test -- --reporter=dot --maxWorkers=1` | Passed: 59/59 across 14 files. |
| Frontend `npm run typecheck` / `npm run build` | Both passed. Build transformed 2745 modules; largest chart chunk remains 426.34 KB raw / 122.88 KB gzip. |
| `docker build --pull=false -t lifelink/frontend:release-check -f Dockerfile .` | Passed from source; image ID `sha256:6b3f603d7bbc8135eb604d9b247bccc926f4f30dbf32748f7f08680379ec77a9`, 109,195,664 bytes; runtime user `nginx`. |
| `docker build --pull=false -t lifelink/backend:release-check -f Dockerfile .` | Passed from source; image ID `sha256:149a4f224dccb00e990d8d6ae4475d4d83a7f5673b4b0ee46d27362e180dc061`, 462,007,475 bytes; runtime user `app`. |
| Trivy 0.77.0 scans of both release-check images | Both completed with vulnerability, misconfiguration, and secret scanners; 0 findings for each image. JSON retained under ignored `.freebuff`. Backend scan downloaded the Java DB (about 968 MiB). |
| `git diff --check` | Passed after test/build/scan work and documentation update. |

The release-check images were not started or substituted for active containers.
The earlier full Maven run was interrupted at the user's request; a fresh full
run after resumption completed successfully as listed above. Controlled
Lighthouse runs, authenticated-route accessibility scans, release-image runtime
smoke/recreation, current-commit GitHub CI, and deployment-level gates remain
open. No commit, push, or merge was performed.

## Final local stabilization addendum â€” 2026-12-12

- Java 21 Maven `verify` completed after all backend changes: 177 tests, 0
  failures, 0 errors, 0 skips; MongoDB and PostgreSQL Testcontainers ran.
- The three list endpoint test classes passed 8/8 for bounded pagination and
  the 100,000-row offset limit. `git diff --check` passed after edits.
- Built the updated backend image from source (ID
  `sha256:f73f06fce273e0eafaca7ea86beafbfd7edcf82019250a1693562938ca108e96`)
  and recreated only the LifeLink backend service. Warm liveness samples were
  20 and 27 ms; readiness was 10 ms. Frontend returned 200 and the unauthenticated
  API proxy returned 401 as expected. The documented local seeded administrator
  login returned 200 through Nginx. MongoDB and existing volumes were not
  replaced.
- Trivy 0.77.0 reported zero vulnerabilities for both runtime images with the
  DB updated 2026-12-12 07:06 UTC. The image report showed secret and
  misconfiguration scanners as not scanned; the repository filesystem scan
  (excluding `.freebuff`) reported zero vulnerabilities, misconfigurations,
  and secrets. Backend and frontend CycloneDX SBOMs were generated in ignored
  `.freebuff/current-release-20261212/`.
- Release blockers remain: Lighthouse median 70 below the target 90, no hosted
  CI run for the uncommitted working tree, and external production privacy,
  clinical, legal, infrastructure, and manual accessibility reviews. No push
  or merge was performed.

## Follow-up verification — 2026-12-12

This entry supersedes the preceding follow-up's open Docker frontend and
Lighthouse statements.

- Rebuilt the frontend release image after adding `Content-Security-Policy`,
  `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, and
  `Permissions-Policy`. The policy permits same-origin geolocation for the
  donor consent flow, self-hosted assets, and same-origin API/WebSocket use.
- A release image started and became healthy on `lifelink_lifelink_net`. A
  temporary container outside the Compose network exited because the image's
  documented Nginx API proxy resolves the Compose service alias `backend`;
  that was a smoke-test setup error, not an image build error.
- Against the image on the correct network, `/`, `/login`, `/dashboard`,
  `/healthz`, and all linked production assets returned HTTP 200. The served
  index SHA-256 matched the local production `dist/index.html`. The response
  included all five configured security headers.
- Chrome Playwright against the release image passed 5/5 public landing tests,
  including the no-red-transition check. The temporary smoke container was
  stopped and auto-removed; the active `:dev` services and database volumes
  were untouched.
- Trivy 0.77.0 rescanned the rebuilt frontend image: 0 vulnerabilities, 0
  misconfigurations, and 0 secrets. The backend image scan remains 0 findings.
- Three controlled mobile Lighthouse runs on the production Vite preview
  scored 71, 68, and 70 (median 70). LCP was 0.94–1.64 s, CLS 0, and TBT
  1.94–4.02 s; accessibility was 98 each run. INP was not reported for this
  static lab route. A 2.18 s long task was unattributable; script evaluation
  totaled about 488 ms, and the deferred analytics chart was not loaded on the
  landing route. The performance target is still unmet, so the code was not
  changed based on an unattributed trace.

The backend release image was then run as non-root `app` against a disposable
MongoDB replica set without a volume; liveness and readiness both returned
HTTP 200. A full isolated release-image smoke stack confirmed the frontend
proxied `/api/v1/auth/me` to the release backend and returned the expected
unauthenticated HTTP 401 `AUTHENTICATION_REQUIRED`; CSP was present on the
proxied response. Docker's predefined network pools were exhausted, so this
temporary network used explicit subnet `10.253.88.0/24`. All temporary
containers and the temporary network were stopped/removed after the check.
The final Trivy filesystem scan (excluding ignored `.freebuff`) also completed
with 0 vulnerabilities, 0 misconfigurations, and 0 secrets.
Authenticated-route accessibility, current-commit GitHub CI, and production
infrastructure/legal/clinical gates remain open. No commit, push, or merge was
performed.

## Release-image browser auth follow-up — 2026-12-12

- Ran the source-built frontend and backend release images against a disposable
  MongoDB 7.0.50 replica set with no mounted volumes.
- Chrome completed donor registration, authenticated dashboard load, reload
  with refresh-session recovery, logout, and a fresh login back to the
  dashboard. No console or page errors were recorded.
- The first attempt returned HTTP 403 because the temporary backend was not
  configured with the browser origin. The repository Compose service already
  derives allowed CORS origins from the frontend port. Setting the matching
  temporary origin made the same flow pass; no product source change was
  warranted.
- Temporary test containers and network were removed. Existing LifeLink and
  unrelated project services and database volumes were untouched.

## Full browser regression — 2026-12-12

- Ran `npm run test:e2e -- --workers=1` against the real frontend development
  server and release backend image, using a disposable seeded MongoDB replica
  set and matching CORS origin.
- Result: **50/50 passed**, 25 each in Chrome and Edge, zero failures/skips.
  Authenticated dashboard, search/filter, donor options, mobile navigation,
  STOMP, public landing, reduced motion, keyboard access, breakpoint, and
  public-page axe scenarios all passed.
- The suite's axe checks cover landing, login, and registration. A separate
  authenticated-route audit was completed afterward; see the following
  section. Temporary database, backend, network, and Vite server were
  removed/stopped at completion.

## Authenticated-route accessibility audit — 2026-12-12

- Scanned 46 role/route combinations for seeded platform admin, blood-bank
  admin, hospital admin, medical staff, and donor accounts with axe WCAG A/AA
  rules in Chrome and Edge.
- All 92 scans completed with zero axe violations. The first combined sweep
  exceeded Playwright's 30-second per-test default before finishing; rerunning
  the bounded audit with a 180-second test budget completed in 1.7 minutes per
  browser. This budget covers the multi-route audit and does not change any
  application request timeout.
- Audit ran against a disposable MongoDB backend, and the temporary spec,
  database, backend, network, and dev server were removed/stopped. Automated
  axe results do not replace manual keyboard and assistive-technology review.

## Java 21 Maven verification lifecycle — 2026-12-12

- The shell had `JAVA_HOME` set to Java 25 while PATH resolved Java 21. Set
  `JAVA_HOME` and PATH locally for the Maven process; no persistent machine
  configuration was changed.
- Executed `project/backend: .\mvnw.cmd -B -ntp verify` using Maven 3.9.11 and
  Temurin Java 21.0.13.1. Result: 177 tests, 0 failures, 0 errors, 0 skipped;
  packaged JAR produced; `BUILD SUCCESS` in 4:06.
- This confirms the CI-configured Maven verify lifecycle for the current
  working tree; hosted current-commit GitHub Actions remains unavailable until
  the user authorizes a push.

## Main branch documentation and repository presentation — 12 December 2026

- Verified `main` at `9aeef349b32aa0c4b2821a33444cc819e57d78f6` and checked
  GitHub Actions run [#22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689):
  all five jobs passed, including Java 21, frontend, MongoDB-backed Chromium,
  Trivy filesystem, and image build/scan plus SBOM publication.
- Updated the root README and current-state notes in user, API, deployment,
  quality, and verification documentation. Historical reports are retained;
  their former “CI pending” status is superseded by the hosted run.
- No application source or database configuration was changed in this
  documentation/presentation increment.
