# Setup Instructions

## Prerequisites

- Java 25
- Maven 3.9+
- Node 20+
- Docker Desktop or another Docker-compatible runtime

## Start PostgreSQL

```bash
docker compose up -d postgres
```

Database defaults:

```text
database: scheduler
username: scheduler
password: scheduler
port: 5432
```

## Start Backend

```bash
cd backend
mvn spring-boot:run
```

The backend runs on `http://localhost:8080`.

Optional environment variables:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/scheduler
export DATABASE_USERNAME=scheduler
export DATABASE_PASSWORD=scheduler
export JWT_SECRET=replace-with-a-strong-32-byte-minimum-secret
export WORKER_ENABLED=true
export WORKER_CONCURRENCY=4
```

Flyway applies the schema on startup.

## Start Frontend

```bash
cd frontend
npm install
npm run dev
```

The dashboard runs on `http://localhost:5173` and proxies `/api` to the backend.

## Run Tests

```bash
cd backend
mvn test

cd ../frontend
npm run test
```

## First Use

1. Register a user.
2. Create a project.
3. Create a queue with a retry policy.
4. Submit an immediate job with payload:

```json
{ "kind": "echo", "message": "hello" }
```

5. Inspect executions, logs, workers, and metrics from the dashboard.
