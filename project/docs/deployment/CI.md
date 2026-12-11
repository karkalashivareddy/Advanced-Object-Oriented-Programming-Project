# Continuous Integration

The active workflow is [`.github/workflows/lifelink-ci.yml`](../../../.github/workflows/lifelink-ci.yml). Latest verified run [`48799298033`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48799298033) passed backend `verify`, frontend checks, filesystem scan, both runtime image scans, and test/JAR/SBOM artifact uploads for `main` at `b21eea717306c0aa3edcb141ed3cb6b6b4dc4f0e`. The container job builds the exact backend JAR produced by the passing `verify` job instead of resolving Maven dependencies twice. Earlier Alpine package findings were closed by updating packages in each final image; no scanner finding was suppressed. Maven Central rate limiting was addressed by sequencing Maven/Trivy, restoring Maven's cache, and reusing the verified JAR.

## Current jobs

| Job | Checks |
| --- | --- |
| Backend | Java 21; runner-provided Maven `verify`, including Testcontainers integration tests; JUnit reports uploaded |
| Frontend | Node 24; `npm ci`, `npm audit --audit-level=high`, TypeScript check, two-worker Vitest with JUnit report, production build |
| Containers | Builds backend/frontend images, fails on unfixed Critical/High Trivy findings, generates CycloneDX SBOM artifacts |
| Security | SHA-pinned Trivy action and pinned scanner version scan repository files, dependencies, secrets, and configuration; Critical/High findings fail the job |

Third-party actions are pinned to commit SHAs. Workflow permissions are read-only. The workflow does not run Playwright, Firefox/WebKit, authenticated-route axe checks, backup/restore, or a full Mongo-backed donor-to-delivery E2E journey. Those remain release gates.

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
