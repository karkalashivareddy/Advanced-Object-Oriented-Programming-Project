# Contributing to LifeLink

LifeLink is an academic project. Issues and carefully scoped contributions are welcome for reproducible defects, documentation corrections, accessibility, and maintainability, but the maintainer makes no commitment to accept or support external changes.

## Before opening an issue

- Search existing issues and documentation first.
- Describe the affected role, route, API, and expected behavior.
- Include a minimal reproduction and sanitized logs where possible.
- Use synthetic records only. Never attach donor, patient, credential, token, or production data.
- For security vulnerabilities, follow [SECURITY.md](SECURITY.md), not a public issue.

## Local development

Use JDK 21, Node.js 24, npm, and Docker Compose for MongoDB-backed integration tests.

1. Follow the [local setup guide](project/docs/deployment/DEPLOYMENT_GUIDE.md).
2. Keep application secrets in the ignored local `.env`; use `.env.example` only as a template.
3. Keep changes focused and preserve the existing Java/Spring and React/TypeScript architecture.
4. Add or update regression tests for behavior changes.

## Verification

Run relevant checks before sharing a change:

```powershell
cd project/backend
./mvnw.cmd -B -ntp verify
```

```powershell
cd project/frontend
npm ci
npm run typecheck
npm test
npm run build
```

MongoDB/Testcontainers and browser E2E checks need a working Docker daemon. State clearly which checks were run and which could not run; do not label an unexecuted check as passing. The [CI workflow](.github/workflows/lifelink-ci.yml) is the authoritative automated gate for pushed changes.

## Domain and safety boundaries

- Keep authorization and organization scoping in the backend.
- Preserve auditability and valid state transitions across donation, screening, inventory, reservation, and dispatch.
- Allocation suggestions are advisory and do not replace clinical verification or crossmatching.
- Do not introduce transfusion compatibility rules without authoritative references and qualified review.
- Do not add real personal data, credentials, or invented production metrics.

The repository has no declared license. Reuse and redistribution terms have not been selected by the owner.
