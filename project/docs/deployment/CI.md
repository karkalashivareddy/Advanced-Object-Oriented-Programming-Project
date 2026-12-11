# Continuous Integration

The active workflow is [`.github/workflows/lifelink-ci.yml`](../../../.github/workflows/lifelink-ci.yml). Main baseline [`48799298033`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48799298033) passed backend `verify`, frontend checks, filesystem scan, both runtime image scans, and test/JAR/SBOM artifact uploads at `b21eea717306c0aa3edcb141ed3cb6b6b4dc4f0e`. Follow-up branch run [`48807936821`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48807936821) passed all five workflow jobs at `74db171aa44e84430ad1575adb56a013e11b6cf2`, including 23 Chromium browser tests against a fresh MongoDB replica-set runtime. The container job builds the exact backend JAR produced by the passing `verify` job instead of resolving Maven dependencies twice. Earlier Alpine package findings were closed by updating packages in each final image; no scanner finding was suppressed. Maven Central rate limiting was addressed by sequencing Maven/Trivy, restoring Maven's cache, and reusing the verified JAR.

## Current jobs

| Job | Checks |
| --- | --- |
| Backend | Java 21; runner-provided Maven `verify`, including Testcontainers integration tests; JUnit reports uploaded |
| Frontend | Node 24; `npm ci`, `npm audit --audit-level=high`, TypeScript check, two-worker Vitest with JUnit report, production build |
| Containers | Builds backend/frontend images, fails on unfixed Critical/High Trivy findings, generates CycloneDX SBOM artifacts |
| Security | SHA-pinned Trivy action and pinned scanner version scan repository files, dependencies, secrets, and configuration; Critical/High findings fail the job |
| Browser integration | Starts an isolated MongoDB replica set and Mongo-backed backend with synthetic demo identities; runs the existing Playwright route, interaction, and public axe checks on Chromium; uploads browser evidence and removes only that run's Compose project and volume |

Third-party actions are pinned to commit SHAs. Workflow permissions are read-only. The Chromium job starts a disposable MongoDB replica set and runs the existing Playwright suite with synthetic demo identities; run `48807936821` passed 23 tests in 45.3 seconds. This does not prove Firefox/WebKit behavior, a full authenticated-route axe audit, backup/restore, or the complete donor-to-delivery business lifecycle. Those remain release gates.

## Local verification

Run from the repository root:

```powershell
Push-Location project/backend
.\mvnw.cmd -B verify
Pop-Location

Push-Location project/frontend
npm ci
npm run typecheck
npm test
npm run build
Pop-Location
```

The local execution record is maintained in [`../quality/TEST_RESULTS.md`](../quality/TEST_RESULTS.md). Check the linked GitHub Actions run for the latest hosted result; a successful run covers only the jobs listed above and does not close the separate E2E, accessibility, performance, or restore-drill gates.
