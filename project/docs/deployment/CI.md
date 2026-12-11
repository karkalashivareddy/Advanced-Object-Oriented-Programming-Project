# Continuous Integration

The active workflow is [`.github/workflows/lifelink-ci.yml`](../../../.github/workflows/lifelink-ci.yml). GitHub discovers it at the repository root. The workflow is installed in this branch, but it has not run on GitHub because the branch has not been pushed; no hosted CI result is claimed.

## Current jobs

| Job | Checks |
| --- | --- |
| Backend | Java 21; `./mvnw -B verify`, including Testcontainers integration tests |
| Frontend | Node 24; `npm ci`, `npm audit --audit-level=high`, TypeScript check, Vitest, production build |
| Security | Pinned Trivy action scanning repository files, dependencies, secrets, and configuration; High/Critical findings fail the job |

Third-party actions are pinned to commit SHAs. Workflow permissions are read-only. The workflow currently does not run Playwright, Firefox/WebKit, authenticated-route axe checks, Docker image builds/scans, SBOM generation, backup/restore, or a full Mongo-backed donor-to-delivery E2E journey. Those remain release gates.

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

The current local execution record is maintained in [`../quality/TEST_RESULTS.md`](../quality/TEST_RESULTS.md). Hosted CI status must be checked from GitHub after pushing the branch.
