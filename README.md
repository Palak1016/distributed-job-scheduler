# Distributed Job Scheduler

Production-inspired distributed job scheduling platform built with Spring Boot, PostgreSQL, React, and JWT authentication.

## What Is Included

- JWT authentication with organization/project ownership.
- Project-scoped queues with priority, pause/resume, concurrency limits, and retry policies.
- Immediate, delayed, scheduled, recurring cron, and batch job creation APIs.
- PostgreSQL-backed atomic job claiming with `FOR UPDATE SKIP LOCKED`.
- Concurrent worker runtime with heartbeats, graceful shutdown, stale lease recovery, retries, execution logs, metrics, and DLQ.
- React dashboard for projects, queues, jobs, executions, logs, workers, metrics, and DLQ replay.
- Flyway schema, ER diagram, architecture diagram, API docs, design notes, and unit tests.

## Repository Layout

```text
backend/   Spring Boot API, worker runtime, Flyway migration, tests
frontend/  React + Vite dashboard
docs/      ER diagram, architecture diagram, API docs, design decisions
```

## Quick Start

Prerequisites: Java 25, Maven 3.9+, Node 20+, Docker.

```bash
docker compose up -d postgres

cd backend
mvn spring-boot:run

cd ../frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

Default backend configuration uses:

```text
DATABASE_URL=jdbc:postgresql://localhost:5432/scheduler
DATABASE_USERNAME=scheduler
DATABASE_PASSWORD=scheduler
JWT_SECRET=change-me-change-me-change-me-change-me-change-me
WORKER_ENABLED=true
WORKER_CONCURRENCY=4
```

## Useful Commands

```bash
cd backend && mvn test
cd frontend && npm run test
cd frontend && npm run build
```

Swagger UI is available at `http://localhost:8080/swagger-ui.html` after the backend starts.

## Documentation

- [Architecture Diagram](docs/ARCHITECTURE.md)
- [ER Diagram](docs/ER_DIAGRAM.md)
- [API Documentation](docs/API.md)
- [Design Decisions](docs/DESIGN_DECISIONS.md)
- [Setup Instructions](docs/SETUP.md)
