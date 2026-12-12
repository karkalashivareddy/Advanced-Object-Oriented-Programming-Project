# LifeLink Deployment & Local Development Guide

Updated: 12 December 2026
Status: MongoDB is the active local Compose database. JPA/PostgreSQL adapters and dependencies remain in source. GitHub Actions run [#22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689) passed all five jobs for `main` commit `9aeef349b32aa0c4b2821a33444cc819e57d78f6`, including backend, frontend, MongoDB-backed Chromium verification, filesystem scanning, image builds/scans, and SBOM publication. A separate isolated backup/restore drill and API workflow checks are recorded in `../quality/TEST_RESULTS.md`; this does not establish a complete browser-driven donor-to-delivery journey or production deployment. The Lighthouse mobile target remains unmet and external production reviews remain outstanding.

## 1. Prerequisites

| Tool | Version used here | Notes |
| --- | --- | --- |
| Docker Engine + Compose plugin | Docker 29.x / Compose v2 | `docker compose version` |
| JDK (host) | any | Only needed for IDE/host runs; containers pin **Java 21**. Host Java 25 works. |
| Node.js | 24 | Matches the frontend Dockerfile builder. |
| Bash or PowerShell | any recent | For the helper scripts and exact commands below. |

Maven is **not** required globally on the host: `project/backend/mvnw` pins Maven `3.9.11` for local builds and tests. The backend Docker build uses the official Maven `3.10.2` / Temurin `21` builder image, so image builds do not download Maven through the wrapper at build time.

## 2. Local development with Compose

From the repository root, either use the helpers or run the exact commands below.

Helper scripts:

```bash
# Bash / Git Bash
./project/scripts/dev.sh

# PowerShell
.\project\scripts\dev.ps1
```

Create `project/docker/.env` from the example, then set unique local values for
`MONGO_ROOT_PASSWORD`, `MONGO_APP_PASSWORD`, and `JWT_SECRET`. Keep `.env`
untracked and do not print or commit it. The verified development ports are
`27019/18080/15173`; the PostgreSQL data volume remains available for recovery.

**Bash / Git Bash:**

```bash
cd project/docker
docker compose --env-file .env up -d --build
docker compose ps
docker compose logs -f backend frontend
curl http://localhost:18080/actuator/health
curl http://localhost:15173/healthz
```

**PowerShell:**

```powershell
Set-Location project\docker
docker compose --env-file .env up -d --build
docker compose ps
docker compose logs -f backend frontend
curl.exe http://localhost:18080/actuator/health
curl.exe http://localhost:15173/healthz
```

The stack starts `lifelink-mongo` as an authenticated `rs0` replica set,
the Spring Boot backend (`SPRING_PROFILES_ACTIVE=mongodb`), and the nginx SPA.
MongoDB host access is loopback-only on port 27019; the backend uses the
replica-set DNS name `mongo:27017` inside the Compose network.

### Default local endpoints and loopback binding

| Service | URL (verified defaults) | Notes |
| --- | --- | --- |
| Frontend SPA | <http://localhost:15173> | nginx container port 8080 â†’ host `FRONTEND_PORT` |
| Backend API | <http://localhost:18080> | Spring profile `mongodb` |
| Backend health | <http://localhost:18080/actuator/health> | Actuator endpoint is enabled |
| Frontend health | <http://localhost:15173/healthz> | nginx static health file |
| MongoDB Compass | `mongodb://lifelink_admin:<MONGO_ROOT_PASSWORD>@127.0.0.1:27019/lifelink?authSource=admin&directConnection=true` | Replace placeholder from ignored `.env`; do not share the password |

The published ports are loopback-bound and overridable with `MONGO_PORT`,
`BACKEND_PORT`, and `FRONTEND_PORT`. Inside Compose, the backend connects to
`mongo:27017` with `replicaSet=rs0`; Compass uses the host URI above. The SPA
proxies same-origin `/api/*` and `/ws/*` to the backend.

Useful commands:

```bash
cd project/docker
docker compose --env-file .env ps
docker compose --env-file .env logs -f backend frontend
docker compose --env-file .env down       # keeps named volumes
# Never use `down -v` if you need to preserve MongoDB or PostgreSQL recovery data.
```

### Vite dev server (optional)

Run `npm run dev` in `project/frontend`. Vite serves on `http://localhost:5173`;
set `VITE_API_PROXY_TARGET=http://127.0.0.1:18080` to use the Mongo-backed
Compose API. For host-run backend, use the `mongodb` profile and the same
MongoDB URI configuration as Compose.

## 3. Environment variable reference

Defaults shown are the **development-only, verified** values from `docker/.env.example`; `JWT_SECRET` has no real committed value (the example holds only a placeholder) and is supplied in the shell.

| Variable | Default | Used by | Purpose |
| --- | --- | --- | --- |
| `MONGO_ROOT_USERNAME` | `lifelink_admin` | mongo | Local Compass/admin user |
| `MONGO_ROOT_PASSWORD` | required in `.env` | mongo | Local MongoDB root password |
| `MONGO_APP_USERNAME` | `lifelink_app` | mongo/backend | App-scoped user |
| `MONGO_APP_PASSWORD` | required in `.env` | mongo/backend | App-scoped MongoDB password |
| `MONGO_PORT` | `27019` | mongo | Host port, bound to `127.0.0.1` only |
| `BACKEND_PORT` | `18080` | backend | Host port for the API |
| `FRONTEND_PORT` | `15173` | frontend | Host port for the SPA |
| `JWT_SECRET` | required in ignored `.env` | backend | HS256 signing key; never commit or print it |
| `SEED_DEMO_DATA` | `true` | backend seeder | Enables synthetic demo records in the MongoDB database |
| `AUTH_RATE_LIMIT_MAX_ATTEMPTS` | `10` | backend | Per IP+account+path auth attempts |
| `AUTH_RATE_LIMIT_WINDOW_SECONDS` | `60` | backend | Rate-limit window |
| `JAVA_OPTS` | `-Xms128m -Xmx512m -XX:MaxRAMPercentage=65.0` | backend | JVM tuning; container has a 768 MB limit |
| `VITE_API_BASE_URL` | `/api` | frontend build arg | Base path baked into the SPA |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:${FRONTEND_PORT:-15173},http://127.0.0.1:${FRONTEND_PORT:-15173}` | backend | Browser origins accepted by CORS and the SockJS handshake; derived from `FRONTEND_PORT` |

Backend configuration notes:

- `JWT_SECRET` is required in **every non-test profile**; no fallback is committed. Missing, short (<32 byte), or test-only keys fail fast.
- `lifelink.seed.enabled` / `SEED_DEMO_DATA` activates `DevelopmentDataSeeder` under the `mongodb` profile as well as legacy development profiles. Seed records are synthetic; use a fresh database for a clean demo.
- Seeded accounts (dev/demo only): `admin@lifelink.local`/`Admin@123!`, `bank@lifelink.local`/`Bank@123!`, `inventory@lifelink.local`/`Inventory@123!`, `hospital@lifelink.local`/`Hospital@123!`, `medical@lifelink.local`/`Medical@123!`, `donor@lifelink.local`/`Donor@123!`. Organizations: Central Blood Bank and LifeCare General Hospital.
- CORS origins default to the backend application's `http://localhost:5173`, and Compose derives both loopback spellings from `FRONTEND_PORT` (verified default `http://localhost:15173,http://127.0.0.1:15173`). Override `CORS_ALLOWED_ORIGINS` explicitly for any other serving origin. Allowed methods: `GET, POST, PATCH, PUT, DELETE, OPTIONS`; allowed headers: `Authorization, Content-Type, X-Correlation-Id, Idempotency-Key, X-Organization-Id`; exposed header: `X-Correlation-Id`; `allowCredentials=false`.
- MongoDB indexes are created by Spring Data auto-index creation. Legacy Flyway SQL migrations remain in source but are disabled in the active Mongo profile.
- Version stack: Spring Boot `4.2.0`, Java `21` target, Maven Wrapper `3.9.11`, MongoDB `7.0.50`.

## 4. Recorded runtime evidence

| Area | Result | Evidence |
| --- | --- | --- |
| Compose stack | MongoDB, backend, and frontend healthy; backend `/actuator/health` and frontend `/healthz` return 200; demo login succeeds with PostgreSQL stopped | Current local verification |
| STOMP (standalone) | Authenticated CONNECT, personal-queue subscribe, notification delivered; frame sequence `CONNECTED`, `MESSAGE` through nginx proxy | [`../evidence/STOMP_SMOKE_RESULT.json`](../evidence/STOMP_SMOKE_RESULT.json) |
| STOMP (browser) | Bearer CONNECT, `/user/queue/notifications` SUBSCRIBE, CONNECTED frame captured from the SPA bridge | [`../evidence/BROWSER_STOMP_RESULT.json`](../evidence/BROWSER_STOMP_RESULT.json) |
| Browser E2E | Playwright 46 passed on Chrome and Edge against the Mongo-backed API; the full business lifecycle workflow remains untested | [`../evidence/PLAYWRIGHT_RESULTS.json`](../evidence/PLAYWRIGHT_RESULTS.json) |
| Unit/integration | Backend 119 tests, 0 failures/errors/skips; frontend 39 unit tests | [`../quality/TEST_RESULTS.md`](../quality/TEST_RESULTS.md) |

The previous clean full backend run passed **154 tests**. A later full run after
adding a completed delivery to the synthetic seed found one fixture error
because the seed consumed an O-positive unit expected by an allocation test.
The seed now uses a dedicated extra dispatch unit; the focused API integration
class passed **18/18** after the fix. The full suite has not been rerun since.
Focused Mongo tests include replica-set transactions, 50-way reservation
contention, auth persistence, geospatial discovery, and lifecycle records.
These results do not imply production readiness or completed SQL removal.

## 5. Production hardening checklist

The Compose stack is a **development/demo** stack. Before any real deployment, all of the following must be addressed:

- [ ] **TLS everywhere** â€” terminate TLS at a reverse proxy / load balancer, redirect HTTP â†’ HTTPS, use HSTS. Never expose plain HTTP to users.
- [ ] **Secrets management** â€” replace `.env` with injected secrets (Docker/Kubernetes secrets or a vault). Rotate the dev password and JWT key; never commit `.env`.
- [ ] **Network segmentation** â€” remove the localhost `ports` block for `db`; put it on an internal network. Only the reverse proxy and backend should be reachable.
- [ ] **Non-root enforcement** â€” both application images drop to unprivileged users (`app` UID 10001 for backend, `nginx` for frontend). Verify the orchestrator does not override this; add read-only root filesystems and dropped capabilities.
- [ ] **Security headers** â€” add CSP, `X-Content-Type-Options: nosniff`, `X-Frame-Options`, and `Referrer-Policy` at the proxy; the dev nginx config is deliberately minimal.
- [ ] **Backups and restore drills** â€” scheduled MongoDB backups with tested restores and a documented retention/HA policy; keep the verified PostgreSQL backup and volume as recovery artifacts.
- [ ] **Observability** â€” structured logs, centralized shipping, metrics and alerting. The Compose healthcheck is only a liveness probe.
- [ ] **Image supply chain** â€” pin image digests, scan images, sign them, and rebuild on base-image patches.
- [ ] **Resource limits and scaling** â€” the `mem_limit`/`cpus` values are dev guards; set production requests/limits and graceful shutdown timeouts. The rate limiter and logout `jti` denylist are single-node only.
- [ ] **Authentication / authorization** â€” the application enforces `/api/**`; nginx does not. Keep server-side method security and org scoping authoritative.
- [ ] **Compliance / data protection** â€” review retention, encryption at rest, and audit logging with the security owner. Audit has no retention/tamper-evidence today.

## 6. Known limitations

1. **No deployment configuration is installed.** There is no Kubernetes, Terraform, or cloud provider configuration in this repository.
2. **CI is installed and the main baseline is green.** Main run [48799298033](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48799298033) passed for `b21eea717306c0aa3edcb141ed3cb6b6b4dc4f0e`. Follow-up branch run [48807936821](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48807936821) also passed; it includes 23 Chromium Playwright checks against a fresh MongoDB-backed runtime at `74db171aa44e84430ad1575adb56a013e11b6cf2`. These runs do not prove the complete donor-to-delivery UI lifecycle, database restore drill, full authenticated accessibility review, or performance targets. See [CI.md](CI.md).
3. **Dev credentials are intentionally weak** and all ports are published on `127.0.0.1`. This is acceptable only on a trusted machine.
4. **Backend Compose healthcheck is a TCP liveness check**, not an HTTP readiness check. `/actuator/health` is implemented and returned HTTP 200 with liveness/readiness groups in the final Compose run, but the container check itself remains TCP-based.
5. **SQL cleanup remains incomplete.** JPA mappings, PostgreSQL/H2/Flyway dependencies, and legacy adapters remain in source even though the Compose backend uses MongoDB. Complete their removal only after porting and preserving regression tests.
6. **Standalone STOMP smoke is retained as server-path evidence.** A SockJS/STOMP script passed through nginx with `CONNECTED`/`MESSAGE`; the SPA also has an authenticated browser bridge, while the REST inbox remains authoritative and polling is the fallback. See [`../evidence/BROWSER_STOMP_RESULT.json`](../evidence/BROWSER_STOMP_RESULT.json).
7. **nginx config is embedded in the frontend Dockerfile** because `project/frontend/` is owned by another workstream. Custom config would need a Dockerfile change.
8. **`.dockerignore` files are provided** in `project/backend/` and `project/frontend/` (both tracked) to keep `target/` and `node_modules/` out of build contexts.
9. **Vite output path is assumed to be `dist`**, the default.
10. **Windows Make** requires a POSIX implementation (Git Bash or Chocolatey `make`); use `dev.ps1` on native PowerShell.
