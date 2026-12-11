# LifeLink System Architecture

Status: current source-based architecture, reviewed 11 December 2026. This document describes the implementation on `main` after the MongoDB profile and Spring Boot 4 migration; it is not a production or clinical certification. The preceding PostgreSQL-centered document is preserved as [historical architecture](SYSTEM_ARCHITECTURE_POSTGRESQL_HISTORICAL.md).

## Runtime overview

LifeLink is a Java 21 / Spring Boot modular monolith and a separately built React 19 / TypeScript SPA. Docker Compose is a local development/demo stack. It runs MongoDB 7.0.50 as a single-member replica set named `rs0`, the backend, and an unprivileged nginx frontend. The replica set enables MongoDB transaction integration testing; it is not high availability.

```mermaid
flowchart LR
  Browser -->|HTTPS in a production deployment; HTTP localhost in development| Nginx
  Nginx -->|/api/v1, /ws, /sockjs| SpringBoot
  SpringBoot -->|active `mongodb` profile| MongoDB
  SpringBoot -->|REST inbox is authoritative| Browser
```

## Backend boundaries

REST controllers validate request DTOs and delegate to services. Services enforce business invariants, role/permission checks, organization scope, transaction boundaries, and audit/outbox behavior. Repository ports are implemented by profile-specific adapters: `@Profile("mongodb")` adapters use Mongo documents and Spring Data Mongo repositories; `@Profile("!mongodb")` adapters use JPA entities and SQL repositories. The default Spring profile and Compose profile are MongoDB. The separate `postgres` profile remains for legacy compatibility and tests; it is not an automatic fallback from MongoDB.

MongoDB persistence and transaction infrastructure lives under `com.lifelink.persistence.mongo` and alongside domain modules. Mongo transactions require a replica set. Numeric references between documents are application-managed; MongoDB does not provide relational foreign keys. Integrity therefore depends on validated service transitions, unique/compound indexes, conditional atomic updates, and integration tests. Mongo index auto-creation is currently enabled. A versioned production migration/index-reconciliation process and formal JSON-schema validators remain open work.

The application has domain modules for identity, organizations, donors/appointments/donations/screening, inventory/storage, emergency requests, allocation, reservations, dispatch, notifications/outbox, audit, and analytics. The intended path is donor → donation → screening → inventory → request → allocation → reservation → dispatch → delivery. Allocation suggestions are advisory and require authorized clinical verification; the software does not claim clinical validation or crossmatch capability.

## Frontend and contracts

The React SPA uses React Router with lazy route loading, TanStack Query for server state, and REST `/api/v1` for the system of record. Authenticated SockJS/STOMP messages invalidate notification caches; the REST inbox remains authoritative when realtime delivery is unavailable. TypeScript API types are maintained in `project/frontend/src` and should be checked against backend DTOs and `docs/architecture/API_CONTRACTS.md` when the API changes.

## Configuration and deployment boundary

- Default profile: `mongodb`; the URI is supplied through `SPRING_MONGODB_URI`.
- Demo seed data is disabled by default; the local Compose file opts in for synthetic demonstration data.
- The Compose stack binds published ports to loopback and keeps the legacy `postgres_data` volume declaration for recovery.
- JWT, Mongo credentials, TLS termination, production network controls, backup/restore, centralized observability, and recovery procedures require deployment-specific operation.
- No cloud provider, production HA topology, legal/DPDP conformance, or clinical approval is asserted.

## Known architecture limitations

MongoDB and PostgreSQL adapters still coexist, and MongoDB parity is not proven for every route by a complete donor-to-delivery browser journey. Mongo collections do not have relational foreign keys. Database initialization/index migration is not yet a versioned production migration system. The current local Compose topology and tests provide repeatable development/integration evidence, not staging or production readiness.

## Source of truth

The implementation is in `project/backend/src/main/java`, profile configuration in `project/backend/src/main/resources`, local orchestration in `project/docker/docker-compose.yml`, and UI in `project/frontend/src`. The older SQL-centric layer map and diagram are retained in the linked historical document rather than treated as current.
