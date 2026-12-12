<div align="center">

<img src="project/docs/assets/lifelink-readme-banner.gif" alt="LifeLink — blood donation coordination" width="100%" />

# LifeLink

### A coordinated path from donor to delivery.

Blood donation coordination for donors, blood banks, and hospitals — with auditable workflows from screening through dispatch.

[![LifeLink CI](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/workflows/lifelink-ci.yml/badge.svg?branch=main)](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/workflows/lifelink-ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-149ECA?logo=react&logoColor=white)
![MongoDB 7](https://img.shields.io/badge/MongoDB-7-47A248?logo=mongodb&logoColor=white)

[Explore the application](#product-tour) · [Run locally](#run-locally) · [Read the architecture](project/docs/architecture/SYSTEM_ARCHITECTURE.md) · [See current CI](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689)

</div>

> LifeLink is an academic software project and local demonstration. Allocation suggestions are advisory; this application is not a clinically validated transfusion decision system or a production deployment.

## The product

LifeLink brings donor coordination and blood-bank operations into one role-scoped application. Its Java backend validates the domain workflow; the React client exposes operational views for donor, blood-bank, hospital, and platform-administration roles.

**Operational lifecycle:** Donor → Appointment → Donation → Screening → Inventory → Emergency request → Allocation → Reservation → Dispatch → Delivery.

The platform includes donor profiles and consent, appointment and donation records, screening, expiring inventory, emergency requests, FEFO allocation suggestions, reservations, dispatch tracking, notifications, audit records, and scoped analytics. Every operational figure shown in the application comes from backend responses; illustrative landing artwork is not live supply data.

## Product tour

Screenshots below were captured from the running application and are kept in [`project/docs/evidence/screenshots`](project/docs/evidence/screenshots/).

<p align="center">
  <img src="project/docs/evidence/screenshots/final_landing_desktop1440.png" alt="LifeLink public landing page on desktop" width="100%" />
</p>

<p align="center"><em>Public experience · responsive product introduction</em></p>

<table>
  <tr>
    <td width="50%"><img src="project/docs/evidence/screenshots/final_dashboard_desktop1440.png" alt="Role-aware operational dashboard" width="100%" /><br /><sub>Role-aware dashboard</sub></td>
    <td width="50%"><img src="project/docs/evidence/screenshots/final_inventory_desktop1440.png" alt="Blood inventory management view" width="100%" /><br /><sub>Inventory and expiry management</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="project/docs/evidence/screenshots/final_requests_desktop1440.png" alt="Emergency request management view" width="100%" /><br /><sub>Emergency requests</sub></td>
    <td width="50%"><img src="project/docs/evidence/screenshots/final_dispatch_desktop1440.png" alt="Dispatch tracking view" width="100%" /><br /><sub>Dispatch tracking</sub></td>
  </tr>
</table>

More desktop, tablet, mobile, reduced-motion, and role-specific captures are available in the [screenshot evidence gallery](project/docs/evidence/screenshots/).

## Architecture

LifeLink is a modular monolith with a separately built single-page web client. MongoDB is the active Docker Compose runtime. Legacy JPA/PostgreSQL code remains in the repository for migration/test compatibility and is not the Compose backend's operational database.

```mermaid
flowchart LR
    D[Donor] --> UI[React 19 / TypeScript SPA]
    B[Blood bank] --> UI
    H[Hospital] --> UI
    A[Platform admin] --> UI
    UI -->|REST /api/v1| API[Spring Boot 4.2 / Java 21]
    UI <-->|Authenticated notifications| WS[WebSocket / SockJS / STOMP]
    API --> S[Domain services and authorization]
    S --> M[(MongoDB 7 replica set)]
    S --> O[Transactional outbox and audit]
    O --> N[Notification delivery]
```

| Layer | Technology and responsibility |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2.0, Spring Security, REST, validation, Actuator, WebSocket/STOMP |
| Web client | React 19, TypeScript 5.9, Vite 7, React Router, TanStack Query, Recharts |
| Active local persistence | MongoDB 7 replica set; domain services enforce state changes and tenant scope |
| Quality | JUnit 5, Mockito, Testcontainers, Vitest, Playwright, axe, Trivy |
| Packaging | Maven Wrapper, npm lockfile, Docker multi-stage images, Nginx, GitHub Actions, CycloneDX SBOMs |

### Role and data boundaries

| Role | Typical scope |
| --- | --- |
| Donor | Own profile, consent, appointments, and donation history |
| Blood-bank administrator / inventory manager | Authorized organization's donors, screening, and stock operations |
| Hospital administrator / medical staff | Authorized organization's requests, allocations, reservations, and dispatch workflow |
| Platform administrator | Platform-level administration and audit capabilities |

The backend makes authorization decisions for every sensitive operation. Frontend visibility is not a security boundary. Nearby donor discovery is consent-based and returns bounded information. See the [security and privacy notes](project/docs/quality/KNOWN_LIMITATIONS.md) for the scope and limitations of the current implementation.

## Verification snapshot

The latest verified source commit on `main` is [`9aeef34`](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/commit/9aeef349b32aa0c4b2821a33444cc819e57d78f6). Its [GitHub Actions run #22](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/runs/48979539689) completed successfully on 12 December 2026.

| Gate | Evidence |
| --- | --- |
| Backend | Java 21 Maven verification: 177 tests, 0 failures, 0 errors, 0 skipped; Testcontainers integrations included |
| Frontend | 59/59 Vitest tests across 14 files; typecheck and production build passed |
| Browser | CI MongoDB-backed Chromium verification passed; separate local Playwright run passed 50/50 across Chrome and Edge |
| Accessibility | 92 automated axe scans across authenticated role/route combinations reported zero WCAG A/AA violations; public routes also scanned. Manual assistive-technology review remains outstanding. |
| Database recovery | Isolated restore recovered 24 collections, 185 documents, and 67 indexes; restored login, inventory, analytics, tenant-scope, and appointment checks passed |
| Containers/security | Source-built backend and frontend image CI jobs and Trivy scans passed; CycloneDX SBOM artifacts were published |
| Performance | Three mobile Lighthouse runs scored 71, 68, and 70 (median 70). The 90-point target is unmet; LCP was 0.94–1.64 s, CLS 0, and INP was not reported in this lab run. |

This evidence supports an **academic/demo build with the listed limitations**, not staging or production readiness. Production infrastructure, deployment-specific TLS/secrets/monitoring, independent privacy/legal and clinical review, and performance improvement remain outstanding. The complete dated commands and boundaries are in [test results](project/docs/quality/TEST_RESULTS.md) and [known limitations](project/docs/quality/KNOWN_LIMITATIONS.md).

## Run locally

### Prerequisites

- JDK 21
- Node.js 24 and npm
- Docker Desktop with Docker Compose
- PowerShell on Windows, or a compatible shell

### Start the Compose stack

```powershell
Copy-Item project/docker/.env.example project/docker/.env
# Edit project/docker/.env and set unique database passwords and a strong random JWT_SECRET.
docker compose --env-file project/docker/.env -f project/docker/docker-compose.yml up -d --build
```

| Service | Local address |
| --- | --- |
| Web application | http://127.0.0.1:15173 |
| Backend health | http://127.0.0.1:18080/actuator/health |
| OpenAPI UI | http://127.0.0.1:18080/swagger-ui.html |

The local/demo profile can seed synthetic users. Refer to the [user guide](project/docs/user-guide/USER_GUIDE.md) for demo access and role workflows. Never reuse demo credentials or synthetic data settings in a deployment with real personal data.

### Run checks without Docker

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
npm audit --audit-level=high
```

MongoDB/Testcontainers integration and browser tests require a working Docker daemon. See the [CI guide](project/docs/deployment/CI.md) for pipeline behavior and reports.

## Documentation

| Topic | Guide |
| --- | --- |
| System and domain architecture | [System architecture](project/docs/architecture/SYSTEM_ARCHITECTURE.md) · [Domain model](project/docs/architecture/DOMAIN_MODEL.md) · [UML/workflows](project/docs/architecture/UML.md) |
| API behavior | [API contracts](project/docs/architecture/API_CONTRACTS.md) · [Swagger UI when running locally](http://127.0.0.1:18080/swagger-ui.html) |
| Development and deployment | [Deployment guide](project/docs/deployment/DEPLOYMENT_GUIDE.md) · [CI guide](project/docs/deployment/CI.md) |
| Quality and risk | [Test results](project/docs/quality/TEST_RESULTS.md) · [Test strategy](project/docs/quality/TEST_STRATEGY.md) · [Known limitations](project/docs/quality/KNOWN_LIMITATIONS.md) |
| Operations | [Backup and restore](project/docs/deployment/MONGODB_BACKUP_RESTORE.md) · [Engineering log](project/docs/reviews/ENGINEERING_LOG_2026-12-12.md) |
| Repository guidance | [Contributing](CONTRIBUTING.md) · [Security reporting](SECURITY.md) |
| Academic deliverables | [AOOP concept mapping](project/docs/academic/AOOP_CONCEPT_MAPPING.md) · [Practical 4](LAB-WORK/PRACTICAL-4/README.md) |

## Project and reuse

Prepared by **Karkala Shiva Reddy** for Advanced Object-Oriented Programming. The academic materials in `LAB-WORK/` are preserved alongside the application. See the [project abstract](project/docs/abstract/LifeLink_Project_Abstract.pdf) and [AOOP mapping](project/docs/academic/AOOP_CONCEPT_MAPPING.md) for course context.

**License:** No `LICENSE` file is currently present. The repository owner has not selected reuse terms; do not assume permission to redistribute or use this code. Third-party dependencies remain subject to their own licenses.

---

<div align="center"><sub>LifeLink · Blood bank coordination · Verified evidence is linked above; limitations are stated explicitly.</sub></div>
