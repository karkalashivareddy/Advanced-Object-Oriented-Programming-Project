![LifeLink animated project banner](project/docs/assets/lifelink-readme-banner.gif)

# LifeLink — Advanced Object-Oriented Programming Project

**Java Spring Boot backend · React/TypeScript web client**

[![Course](https://img.shields.io/badge/Course-Advanced%20Object--Oriented%20Programming-1F6FEB?style=for-the-badge)](#)
[![Student](https://img.shields.io/badge/Student-Karkala%20Shiva%20Reddy-2EA043?style=for-the-badge)](#)
[![Student ID](https://img.shields.io/badge/ID-2520030105-8957E5?style=for-the-badge)](#)
[![Status](https://img.shields.io/badge/Status-Release%20readiness%20in%20progress-C2414B?style=for-the-badge)](#)
[![LifeLink CI](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/workflows/lifelink-ci.yml/badge.svg?branch=main)](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project/actions/workflows/lifelink-ci.yml)

LifeLink coordinates donor profiles, donation screening, blood-unit inventory, hospital requests, allocation and reservation workflows, dispatch, notifications, audit records, and scoped analytics. The Java backend owns every business rule; the React client presents those verified workflows through a responsive web interface.

> This repository documents an implemented academic project and its local verification. It is not a production deployment.

| Section | Link |
| :--- | :--- |
| Student information | [Details](#student-information) |
| Project overview | [Overview](#project-overview) |
| Architecture | [Architecture](#architecture) |
| AOOP concepts | [Concept mapping](#aoop-concepts-demonstrated) |
| Run locally | [Getting started](#getting-started) |
| Verification | [Evidence](#verification-evidence) |
| Documentation | [Deliverables](#documentation-and-deliverables) |
| Lab work | [Practical 4 README](LAB-WORK/PRACTICAL-4/README.md) |

---

## Student information

| Field | Details |
| :--- | :--- |
| **Student name** | Karkala Shiva Reddy |
| **Student ID** | 2520030105 |
| **Subject** | Advanced Object-Oriented Programming |
| **Project title** | LifeLink — Blood Bank Coordination Platform |
| **Repository** | [Advanced-Object-Oriented-Programming-Project](https://github.com/karkalashivareddy/Advanced-Object-Oriented-Programming-Project) |
| **Implementation status** | Academic/demo build; release readiness in progress |
| **Last reviewed** | 12 December 2026 |

The abstract submission form also lists additional team members and administrative fields. Those fields remain in the corrected abstract source; any roster discrepancy requires human confirmation and is not silently changed here.

---

## Project overview

The domain path is **donor → donation → inventory → request → allocation → reservation → dispatch → delivery**. Each transition is enforced in Java services and domain entities, not in the browser.

The application is a modular Java monolith with a separate static web client:

- **Java 21 / Spring Boot 4.2.0** owns entities, invariants, validation, transactions, authorization decisions, repository queries, and analytics calculations.
- **React 19 / TypeScript 5.9 / Vite 7** provides forms, tables, charts, role-aware navigation, loading and empty states, and reduced-motion support.
- **MongoDB 7 replica set** is the active Docker Compose runtime. Legacy JPA/PostgreSQL adapters and dependencies remain in source and are not yet removed.
- **REST `/api/v1`** is the client/server contract. Authenticated **SockJS/STOMP over `/ws`** invalidates notification caches; the REST inbox remains authoritative.

Java is the primary implementation language for the AOOP assessment. React/TypeScript is retained by project decision for the web interface; the application is not described as Java-only or Vaadin-based.

---

## Architecture

| Area | Selection |
| :--- | :--- |
| Backend language | Java 21 |
| Backend framework | Spring Boot 4.2.0 — Web MVC, Security, Data MongoDB, Validation, WebSocket/STOMP, Actuator, springdoc OpenAPI |
| Frontend | React 19, TypeScript 5.9, Vite 7.3, React Router 7, TanStack Query 5, Recharts 3, SockJS + STOMP.js, lucide-react, self-hosted Fraunces/Geist/Geist Mono variable fonts |
| Active database | MongoDB 7 `rs0` replica set via Docker Compose; local Compass port `27019` |
| Legacy persistence | JPA/PostgreSQL adapters and Flyway files remain for migration compatibility; MongoDB is used by the Compose backend |
| Build | Maven Wrapper 3.9.11 (`project/backend`), npm (`project/frontend`) |
| Tests | JUnit 5, Mockito, Spring Boot Test, Testcontainers, Vitest, Playwright |
| Local runtime | Docker Compose: authenticated MongoDB replica set, Spring Boot backend, nginx-served SPA |

```text
Advanced-Object-Oriented-Programming-Project/
├── README.md                         # This overview
├── LAB-WORK/                         # Course lab work, including Practical 4
│   └── PRACTICAL-4/README.md         # Practical 4 evidence and case studies
└── project/
    ├── backend/                      # Java 21 / Spring Boot Maven application
    │   └── src/main/java/com/lifelink/
    ├── frontend/                     # React/TypeScript Vite SPA
    │   ├── src/
    │   ├── e2e/
    │   ├── scripts/
    │   └── docs/
    ├── docker/                       # Local Compose stack
    └── docs/                         # Architecture, academic mapping, evidence, reviews
```

---

## AOOP concepts demonstrated

| Concept | Where it appears |
| :--- | :--- |
| Encapsulation | `BloodUnit`, `EmergencyRequest`, `Reservation`, `Dispatch` expose guarded transition methods |
| Inheritance | Domain aggregates share `BaseEntity`; `LifeLinkException` heads the typed exception hierarchy |
| Polymorphism | Interchangeable `AllocationStrategy` and `CompatibilitySpecification` implementations |
| Abstraction / interfaces | Repositories, strategies, notification channels, and DTO records |
| Exception handling | `GlobalExceptionHandler` maps typed exceptions to stable API error codes |
| Collections and generics | `List<BloodUnit>`, `Set<Long>`, `Page<T>`, `Specification<T>`, typed API envelopes |
| Design patterns | Repository, Strategy, Specification, DTO, Transactional Outbox, Idempotency Key |
| Separation of concerns | Controllers, services, domain entities, repositories, security configuration, DTOs |

Class-by-class evidence is in [AOOP concept mapping](project/docs/academic/AOOP_CONCEPT_MAPPING.md).

---

## Getting started

### Prerequisites

- JDK 21 — the Maven Wrapper downloads Maven 3.9.11
- Node.js 24 and npm 11
- Docker Desktop / Docker Compose for the MongoDB-backed stack
- PowerShell on Windows, or an equivalent shell

### Run the complete local stack

```powershell
Copy-Item project/docker/.env.example project/docker/.env
# Edit project/docker/.env: set unique MongoDB passwords and a random JWT_SECRET.
docker compose --env-file project/docker/.env -f project/docker/docker-compose.yml up -d --build
```

| Service | URL |
| :--- | :--- |
| SPA | `http://127.0.0.1:15173` |
| Backend health | `http://127.0.0.1:18080/actuator/health` |
| MongoDB Compass | `mongodb://lifelink_admin:<MONGO_ROOT_PASSWORD>@127.0.0.1:27019/lifelink?authSource=admin&directConnection=true` |

The backend and browser use the synthetic MongoDB seed data. Demo credentials are development fixtures only; see the [user guide](project/docs/user-guide/USER_GUIDE.md). Do not enable them outside a local or demo profile.

### Checks

```powershell
cd project/backend
.\mvnw.cmd test
```

```powershell
cd project/frontend
npm ci
npm run typecheck
npm test
npm run build
npm audit --audit-level=high
```

With the Compose backend available:

```powershell
cd project/frontend
$env:VITE_API_PROXY_TARGET = 'http://127.0.0.1:18080'
npm run test:e2e
```

---

## Verification evidence

| Gate | Recorded result |
| :--- | :--- |
| Backend | Java 21 Maven `verify`: 177 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS` (12 Dec 2026). MongoDB and PostgreSQL Testcontainers-backed tests ran. |
| Frontend | Vitest: 59/59 across 14 files; TypeScript check and production build passed. Largest emitted chunk remains `AnalyticsBarChart` at 426.34 kB raw / 122.88 kB gzip. |
| Browser E2E | 50/50 Playwright tests passed across Chrome and Edge on a disposable seeded MongoDB backend. A separate release-image browser journey passed registration, dashboard, reload/refresh, logout, and login. |
| Accessibility | 92/92 axe WCAG A/AA scans passed across 46 authenticated role/route combinations in Chrome and Edge; public landing, login, and registration scans also passed. Automated scans do not certify WCAG conformance or replace manual assistive-technology review. |
| MongoDB workflow and recovery | Donor-to-delivery API integration passed against disposable MongoDB. Backup restoration recovered 24 collections, 185 documents, and 67 indexes; restored login, inventory, analytics, organization scope, and donor appointment checks passed. |
| Docker and security | Backend and frontend images built from source; local LifeLink app containers run those images and are healthy. Trivy 0.77.0 found zero vulnerabilities in both images; the repository filesystem scan found zero vulnerabilities, misconfigurations, or secrets (`.freebuff` excluded). MongoDB and its existing volumes were preserved. |
| Performance | Lighthouse 13.8.0 mobile landing runs scored 71, 68, and 70 (median 70); LCP 0.94–1.64 s; CLS 0; TBT 1.94–4.02 s. The 90-point performance target is unmet; INP was not reported in this lab run. |
| Hosted CI | No GitHub Actions run exists for the current uncommitted working tree. The latest remote checks apply to an older commit; do not treat them as current-branch verification. |

This is a verified local academic/demo build, not a production deployment. Release readiness remains open: the Lighthouse target is unmet, hosted CI has not run on the current changes, and production infrastructure, privacy/legal review, and clinical review require independent external work. MongoDB is the active Compose runtime; legacy JPA/PostgreSQL support remains in the codebase and is still documented as a supported legacy/test profile. No production, clinical, or legal-compliance claim is made.

Full commands, dated evidence, and limitations are in the [test results](project/docs/quality/TEST_RESULTS.md), the [release-readiness audit](project/docs/reviews/RELEASE_READINESS_AUDIT_2026-12-11.md), and the [CI guide](project/docs/deployment/CI.md).

---

## Documentation and deliverables

- [Corrected abstract PDF](project/docs/abstract/LifeLink_Project_Abstract.pdf)
- [Editable abstract source](project/docs/abstract/LifeLink_Project_Abstract.docx)
- [Abstract validation evidence](project/docs/evidence/ABSTRACT_PDF_VALIDATION.json)
- [Project proposal](project/docs/proposal/PROJECT_PROPOSAL.md)
- [System architecture](project/docs/architecture/SYSTEM_ARCHITECTURE.md)
- [API contracts](project/docs/architecture/API_CONTRACTS.md)
- [Domain model](project/docs/architecture/DOMAIN_MODEL.md)
- [UML and workflows](project/docs/architecture/UML.md)
- [AOOP concept mapping](project/docs/academic/AOOP_CONCEPT_MAPPING.md)
- [User guide](project/docs/user-guide/USER_GUIDE.md)
- [Deployment guide](project/docs/deployment/DEPLOYMENT_GUIDE.md)
- [Test results](project/docs/quality/TEST_RESULTS.md)
- [Release-readiness audit](project/docs/reviews/RELEASE_READINESS_AUDIT_2026-12-11.md)
- [CI workflow guide](project/docs/deployment/CI.md)
- [Known limitations](project/docs/quality/KNOWN_LIMITATIONS.md)
- [Product and engineering research](project/docs/reviews/LIFELINK_PRODUCT_AND_ENGINEERING_RESEARCH.md)
- [Full repository audit](project/docs/reviews/LIFELINK_FULL_REPOSITORY_AUDIT.md)
- [AOOP implementation map](project/docs/reviews/AOOP_IMPLEMENTATION_MAP.md)
- [Browser evidence](project/docs/evidence/)
- [Lab work — Practical 4](LAB-WORK/PRACTICAL-4/README.md)

---

## Academic integrity

This repository contains original academic work prepared for the Advanced Object-Oriented Programming course. Course reference material under `LAB-WORK/` is preserved separately from the LifeLink application. External libraries and frameworks are used under their published licences. Demo credentials are local development fixtures and must not be used in production.

The animated banners in this README and the lab-work README are original local artwork generated by [`project/frontend/scripts/build-readme-assets.mjs`](project/frontend/scripts/build-readme-assets.mjs). They contain no third-party photography or invented claims.

---

## Author

**Karkala Shiva Reddy**

Student ID: **2520030105**

GitHub: [@karkalashivareddy](https://github.com/karkalashivareddy)
