# Known Limitations

Current-state index: 12 December 2026. Historical dated findings below are
preserved. The verified source is on `main` at `9aeef349b32aa0c4b2821a33444cc819e57d78f6`;
[GitHub Actions run #22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689)
passed all five jobs. The **Current hosted CI update** at the end of this document
supersedes earlier same-day statements that CI was pending. Lighthouse remains
below its target, and external production gates remain open. **No
production-readiness claim is made.**

## Current runtime corrections — 12 December 2026

- The active Docker Compose backend uses the `mongodb` Spring profile. In that
  profile, logout revocations use `MongoAccessTokenRevocationStore` and
  authentication/donor-discovery throttling use `MongoRateLimitStore`, sharing
  state through MongoDB for instances connected to that database. In-memory
  stores remain for non-Mongo profiles and direct test constructors. Older
  statements below that describe the active Mongo runtime as process-local are
  superseded.
- This wiring does not establish production suitability by itself. Database
  availability, credentials, TTL index creation, replica-set topology,
  monitoring, retention and recovery still need deployment-specific verification.
- Emergency-request, reservation and dispatch listings now use bounded,
  database-side filters and pagination. Regression coverage was added for MongoDB
  and legacy JPA adapters where applicable.
- User listing now also validates allowed sort fields, caps page size, rejects
  offsets above 100,000 and limits search text to 100 characters. The focused
  `UserServiceScopingTest` and `ControllerValidationTest` run passed 13 tests
  after this change.
- MongoDB backup and restore scripts and a runbook were added. A disposable clean
  MongoDB restore drill verified two synthetic records and expected indexes. The
  application was not started against the restored database, so end-to-end
  recovery remains unverified.
- Current local verification: the last full backend `mvn verify` passed 168
  tests with 0 failures, errors or skips before the final user-list bounds
  change; its two focused test classes then passed 13 tests after that change.
  Frontend Vitest passed 59 tests in 14 files after the final motion removal,
  and typecheck plus production build passed. Playwright ran 50 executions across
  Chrome and Edge: 40 passed and 10 failed before authenticated pages loaded,
  with the login request left pending. During that run MongoDB logged write
  conflicts and heartbeat read timeouts. A later direct Docker browser smoke
  loaded landing and login with HTTP 200, no browser errors, and no transition or
  progress selectors. The backend health endpoint took 9.7 seconds; a real admin
  sign-in received no response within 45 seconds. Treat authenticated E2E as
  failed. The run record is
  [`PLAYWRIGHT_RUNTIME_FAILURES_2026-12-12.md`](../evidence/PLAYWRIGHT_RUNTIME_FAILURES_2026-12-12.md).
- The red route-progress/wipe transition and the separate crimson top
  scroll-progress line were removed from the frontend source and latest
  production build. The rebuilt `index.html` was copied into only the LifeLink
  frontend container and its SHA-256 matched the local build. A direct Docker
  Chrome check loaded `/` and `/login`, found zero route-progress/wipe/scroll
  selectors, and saw zero page errors. The static crimson LifeLink brand curve
  remains. Dockerfile reproducibility is still open.
- CI currently has no source-level SAST job and no authenticated-route axe gate.
  The Trivy filesystem/container scans and public-page axe checks do not replace
  those checks. Add both before treating security/accessibility CI as complete.

## Current release verification follow-up — 12 December 2026

This dated section supersedes earlier same-day failure notes above when they
conflict. Verification was performed on the uncommitted working tree; current
hosted CI is therefore still pending.

- Backend: Java 21 Maven `verify` completed with 177 tests, 0 failures, 0 errors,
  and 0 skips after the deep-page-offset guard was added. The three list test
  classes also passed 8/8 in a targeted run.
- Frontend: 59/59 Vitest tests passed across 14 files; typecheck and production
  build passed. The source-built frontend and backend release images passed
  health/runtime checks. The active local LifeLink frontend/backend containers
  were updated to those image builds; MongoDB 7.0.14 and its existing volumes
  were left untouched.
- Browser: 50/50 Playwright tests passed across Chrome and Edge against a
  disposable seeded MongoDB backend. A separate browser flow passed donor
  registration, dashboard, refresh after reload, logout, and login. The
  authenticated axe sweep covered 46 role/route combinations per browser (92
  total), with zero axe WCAG A/AA violations. Manual assistive-technology
  review remains outstanding.
- MongoDB workflow/recovery: donor-to-delivery API integration passed against
  disposable MongoDB. Backup restore recovered 24 collections, 185 documents,
  and 67 indexes; restored login, inventory, analytics, organization scope,
  and donor appointment checks passed.
- Security: Trivy 0.77.0 found zero vulnerabilities in the source-built backend
  and frontend images. The repository filesystem scan found zero
  vulnerabilities, misconfigurations, or secrets with `.freebuff` excluded.
  The image scan output did not report separate secret or misconfiguration
  results. CI still has no source-level SAST job; this is a verification gap,
  not a clean SAST result.
- Performance: three Lighthouse mobile runs scored 71, 68, and 70 (median 70),
  with LCP 0.94–1.64 s, CLS 0, and TBT 1.94–4.02 s. The 90-point target is not
  met; the longest task was unattributed, so no speculative chart rewrite was
  made. INP was not reported by this static lab run.
- Release blockers: no hosted CI run covers the current uncommitted diff; the
  Lighthouse target is unmet; manual accessibility, production infrastructure,
  privacy/legal, and clinical reviews remain external or deployment-specific
  gates. The local Compose stack is an academic/demo environment, not HA or a
  production deployment.

## Current redesign addendum — 27 November 2026

- Frontend gates now record **54 Vitest tests in 11 files**, a passing typecheck/build, **0 high/critical dependency vulnerabilities**, and **46 Playwright executions** (23 specs × Chrome and Edge). Item 23 below preserves its older count as history; use the current number above.
- Backend rerun records **135 tests run, 0 failures, 0 errors, 8 skipped**. The 8 skips are the Docker-dependent PostgreSQL Testcontainers classes (`PostgresAuditSearchTest`, `PostgresIdempotencyConcurrencyTest`) because the Docker daemon was unavailable. Earlier Docker-backed evidence is historical and is not relabelled as current.
- Axe WCAG A/AA scans found **zero violations on `/`, `/login`, and `/register`** in both browsers. This is route-level evidence, not a full application audit, screen-reader test, formal WCAG 2.2 conformance, or Lighthouse result.
- Most authenticated operational pages still use the existing high-density layout plus global brand CSS; the cinematic redesign was concentrated on public/entry surfaces, the shell, and shared primitives. A full individual redesign of every authenticated route was not performed.
- Reduced-motion, forced-colors, keyboard, breakpoint, and failed-resource checks were executed in Chrome and Edge. Screenshots at 360/390/768/1024/1280/1536 px were captured through DOM/computed-style/containment probes but were not manually viewed by the auditing model.
- The design kit is available only in the Vite DEV build at `/__kit`; it is not a production route or customer-facing feature.
- Motion remains CSS/SVG/rAF only. The allowed `motion` dependency was not installed; Tailwind, shadcn, Three.js/R3F, GSAP, and Google Fonts CDN were not introduced.
- The landing vessel story is explicitly illustrative and is not live supply data. No landing statistics endpoint was invented; all operational numbers come from real API responses or honest empty/unavailable states.
- The exact nearby-discovery note and exact RBC compatibility note are rendered and asserted by tests. The 64-pair RBC matrix is red-cell-only teaching material, not a clinical decision table or a duplicate allocation engine.
- No clinical validation, FHIR mapping, production deployment, penetration test,
  load/soak test, application-level recovery verification, or multi-instance
  deployment proof was added in this increment.

The numbered items below are retained as the detailed baseline limitation register; where a count or date differs from this addendum, this addendum is current.

Status labels: **V** verified by an executed probe · **I** implemented but not
runtime-verified · **N** not implemented · **B** blocked by environment/scope.
Items describe residual limitations even where the related feature is Verified.

## Runtime and security

### Nearby donor discovery (new, local/demo scope)

- Search is consent-gated and tenant-permission checked. It returns distance bands
  and freshness only; exact donor coordinates and contact fields are withheld.
- Radius search is straight-line Haversine with a database bounding-box prefilter;
  no road routing, travel-time estimate, public map tiles, geocoding or donor-contact
  mediation is implemented.
- Results are capped at 50 and locations older than 30 days are excluded.
- The 20 requests/minute guard is process-local. A multi-instance or public deployment
  needs a shared gateway limiter and operational monitoring.
- Synthetic discovery profiles use clearly fake `.local` accounts and demo coordinates
  only when the development seed property is enabled. The UI displays a runtime demo-data
  banner from the backend configuration flag.

1. **No MFA.** (N) Login accepts email + password only; no second factor.
2. **No breach-password check.** (N) Basic password validation only; no screening
   against known-compromised password lists.
3. **Logout revocation is process-local.** (I/N) `AuthService.revokeAccessToken`
   stores each logout `jti` in an in-memory map: it is lost on restart and is not
   shared across replicas. The persistent `token_version` in V5 covers password
   changes, lock/disable and re-enable irreversibly, but does **not** make
   per-token logout revocation cluster-wide. Multi-instance deployments need a
   shared denylist or very short access-token TTL.
4. **Rate limiting is single-node.** (I) Auth paths are limited in memory to
   10 attempts / 60 s per IP + account + path (login, register, refresh),
   returning `429 RATE_LIMITED`. No shared store exists, so a multi-instance
   deployment would not share counters.
5. **Lockout is database-local.** (I) Failed-login lockout persists in
   `login_attempts`, but there is no cross-service coordination or
   admin-configurable policy endpoint.
6. **No TLS in the local stack.** (N) Compose binds HTTP ports to `127.0.0.1`;
   production TLS termination, certificates, and secret management are not
   configured.
7. **No production secrets management.** (N) `JWT_SECRET` must be supplied
   externally and fails fast when absent in non-test profiles; no vault/KMS
   integration, rotation schedule, or committed fallback exists.
8. **No image pinning.** (N) Compose builds `:dev` images from source rather than
   pinning immutable digests; no SBOM or supply-chain signing is present.
9. **UI enforcement is cosmetic.** (I) React permission checks hide controls;
   the backend is authoritative. This is intentional, not client-side security.

## Tenancy and audit

10. **Organization header is per-request.** (I) `X-Organization-Id` is validated
    against memberships by `TenantAccessService`; it is not a token claim.
    Analytics now uses that validated header (platform admins may omit it for a
    global view), but callers must still send it when switching scope.
11. **No audit retention or tamper evidence.** (N) `audit_events` is append-only
    in practice (save/query only): no archival, deletion schedule, hashing, or
    tamper-evidence chain.
12. **Correlation ids are request-scoped.** (I) They link responses, errors,
    logs, audit rows, and outbox events but are not distributed trace ids.

## Notifications and WebSocket

13. **Browser STOMP is verified, but delivery semantics are narrow.** (V) A
    standalone smoke test recorded the authenticated SockJS/websocket handshake,
    own-queue `SUBSCRIBE`, and a delivered message
    ([STOMP_SMOKE_RESULT.json](../evidence/STOMP_SMOKE_RESULT.json)). The SPA now
    opens an authenticated browser bridge and subscribes to
    `/user/queue/notifications`
    ([BROWSER_STOMP_RESULT.json](../evidence/BROWSER_STOMP_RESULT.json)), but the
    event only invalidates React Query caches; REST remains authoritative. The
    focused browser capture recorded zero REST polls, while Playwright separately
    verifies polling exists. No client→server workflow is supported.
14. **No client→server STOMP messaging.** (N) `SEND` frames are rejected because
    there are no `@MessageMapping` handlers; notifications are one-way
    (server→client) and the REST inbox remains the reliable fallback.
15. **Outbox is narrow.** (I/N) `outbox_events` carries `notification.created`
    intents only — no generic domain-event bus, no `SKIP LOCKED` claim, no
    `(userId,eventId)` deduplication constraint, no per-aggregate ordering, and
    no exported lag metrics. There is no distributed lease for stranded
    `PROCESSING` rows.
16. **Cross-tab refresh coordination not runtime-verified.** (I) The frontend
    uses a single-flight refresh promise in one tab; multiple tabs sharing
    `sessionStorage` are not covered by a recorded test.

## Data, concurrency, and operations

17. **H2 is the fast-test database.** (V + I) Flyway `V1`–`V5` are validated by
    Hibernate in the H2 integration run, Testcontainers PostgreSQL 16 covers
    contention, and the Compose `postgres` profile was probed live
    ([COMPOSE_VERIFICATION.json](../evidence/COMPOSE_VERIFICATION.json)). None of
    this is a substitute for production-scale PostgreSQL tuning.
18. **No automatic optimistic-retry loop.** (I) Stale writes and lock races
    surface as `409 CONCURRENCY_CONFLICT`; clients must retry, and callers that
    ignore 409 will lose the operation.
19. **Idempotency records are not garbage-collected.** (N) `idempotency_records`
    and completed outbox rows grow without a retention job. Keys are capped at
    120 characters, but there is no expiry policy.
20. **Storage location on a unit is free text.** (I) `BloodUnit.storageLocation`
    is a string; `storage_locations` is reference data, not a foreign key.
21. **No load, soak, penetration, or backup/restore tests.** (N) Performance,
    failure-recovery, and security-resilience characteristics are unknown.
22. **No CI execution.** (B) Root `.github/workflows` is outside the permitted
    edit scope; `project/deployment/github-actions.yml` is a template and has not
    run. GitHub CLI 2.97.0 is installed but no Actions workflow was executed.
23. **E2E coverage is still bounded.** (V + I) 9 scenarios passed on Chrome and
    Edge, for 18 executions
    ([PLAYWRIGHT_RESULTS.json](../evidence/PLAYWRIGHT_RESULTS.json)); there are no
    visual snapshot baselines, complete donation-to-delivery browser journeys, or
    a wider browser/device matrix. Workers are fixed at `2` to avoid races against
    the live seeded backend.
24. **Historical review records are intentionally dated.** (I)
    [`FINAL_INDEPENDENT_REVIEW.md`](../reviews/FINAL_INDEPENDENT_REVIEW.md) and
    [`PHASE_2_GAP_ANALYSIS.md`](../reviews/PHASE_2_GAP_ANALYSIS.md) preserve
    pre-fix counts and verdicts with dated supersession notes. They are not
    current status; this file, [`TEST_RESULTS.md`](TEST_RESULTS.md),
    [`CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md`](../reviews/CURRENT_STATE_ENGINEERING_AND_DESIGN_AUDIT.md),
    and the linked JSON evidence are authoritative.
25. **Manual visual inspection was unavailable.** (B) Screenshots and PDF page
    renders were validated through DOM measurements, computed styles, extracted
    text, and render artifacts, not by a human viewing each image.
26. **Some documentation remains historical by design.** (I) The original
    abstract and its verification PDF are preserved unchanged; the corrected
    PDF is a separate file. Administrative roster, section, team, course-code,
    and faculty details require human confirmation.
27. **PDF is not a Word export.** (B) The Word COM export attempt hung and was
    terminated; the validated PDF was edited from the supplied verification PDF
    with PyMuPDF so the original monochrome form layout is preserved. It is not
    a byte-for-byte Word rendering of the DOCX.

## Design deviations from the original academic plan

28. **Flat packages.** (I) Modules are flat `com.lifelink.<module>` packages, not
    `api`/`application`/`domain`/`infrastructure` sub-packages.
29. **No typed identifiers.** (I) Entity ids are `Long` with a separate public
    `publicId` string; no typed-id wrapper classes exist.
30. **Framework-coupled domain.** (I) Entities carry JPA annotations; there is no
    framework-free domain layer, ArchUnit suite, or reflection test asserting
    `final` classes / no setters.
31. **Narrow design patterns.** (I) Real `AllocationStrategy`, `FefoStrategy`,
    and specification classes exist, but there is no `BloodUnitFactory`, no
    Template Method hierarchy, and no generic observer bus beyond the outbox.
32. **Historical docs superseded.** (I) The proposal and initial audit are
    preserved as dated baselines; their "planned/no implementation" statements
    are not current. See
    [`../proposal/PROJECT_PROPOSAL.md`](../proposal/PROJECT_PROPOSAL.md) and
    [`../audit/INITIAL_REPOSITORY_AUDIT.md`](../audit/INITIAL_REPOSITORY_AUDIT.md).

## Current hosted CI update — 12 December 2026

The preceding local verification notes accurately describe their point in
time. Afterward, `main` commit `9aeef349b32aa0c4b2821a33444cc819e57d78f6`
passed [LifeLink CI run #22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689):
Java 21 backend tests, Node 24 frontend checks, MongoDB-backed Chromium
verification, Trivy filesystem scan, and container image build/scan with SBOM
publication. This closes the current-commit hosted-CI limitation recorded in
older entries. It does not close the Lighthouse target, manual accessibility
review, deployment-specific security/operations, privacy/legal, or clinical
review limitations.
