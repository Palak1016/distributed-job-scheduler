# API Documentation

All protected endpoints require:

```http
Authorization: Bearer <jwt>
```

Swagger UI: `http://localhost:8080/swagger-ui.html`

## Authentication

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/auth/register` | Create user and default organization |
| `POST` | `/api/auth/login` | Return JWT and memberships |
| `GET` | `/api/auth/me` | Return current user and memberships |

## Projects

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/projects` | Create project in an organization |
| `GET` | `/api/projects?organizationId=` | List visible projects |
| `GET` | `/api/projects/{projectId}` | Get project |

## Queues

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/queues` | Create queue with retry policy |
| `GET` | `/api/queues?projectId=` | List project queues |
| `GET` | `/api/queues/{queueId}` | Get queue configuration |
| `PATCH` | `/api/queues/{queueId}` | Update queue config/retry policy |
| `POST` | `/api/queues/{queueId}/pause` | Pause claiming |
| `POST` | `/api/queues/{queueId}/resume` | Resume claiming |
| `GET` | `/api/queues/{queueId}/stats` | Queue status counts |

## Jobs

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/jobs` | Create immediate, delayed, scheduled, or recurring job |
| `POST` | `/api/jobs/batch` | Create a batch of jobs |
| `GET` | `/api/jobs?queueId=&status=&page=&size=` | Paginated job explorer |
| `GET` | `/api/jobs/{jobId}` | Get job details |
| `POST` | `/api/jobs/{jobId}/cancel` | Cancel queued/scheduled job |
| `POST` | `/api/jobs/{jobId}/retry` | Replay failed/cancelled/DLQ job |
| `GET` | `/api/jobs/{jobId}/executions` | Execution attempts |
| `GET` | `/api/jobs/{jobId}/logs` | Execution logs |

### Create Job Example

```json
{
  "queueId": "0c88f902-12fa-4c11-8630-e7fd35a2b042",
  "type": "DELAYED",
  "payload": { "kind": "echo", "message": "hello", "sleepMs": 500 },
  "priority": 10,
  "idempotencyKey": "invoice-123",
  "delaySeconds": 30
}
```

Recurring jobs use Spring cron syntax with seconds, for example:

```json
{
  "queueId": "0c88f902-12fa-4c11-8630-e7fd35a2b042",
  "type": "RECURRING",
  "payload": { "kind": "echo", "task": "heartbeat" },
  "cronExpression": "0 */5 * * * *"
}
```

HTTP jobs are executed by the default executor:

```json
{
  "queueId": "0c88f902-12fa-4c11-8630-e7fd35a2b042",
  "type": "IMMEDIATE",
  "payload": {
    "kind": "http",
    "method": "POST",
    "url": "https://example.com/webhook",
    "body": { "event": "job.created" }
  }
}
```

## Dead Letter Queue

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/dead-letter?queueId=` | List DLQ entries |
| `POST` | `/api/dead-letter/{entryId}/replay` | Replay DLQ entry |

## Workers And Metrics

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/workers` | Worker status and heartbeat data |
| `GET` | `/api/metrics/dashboard` | Dashboard metrics and queue throughput |

## Error Shape

```json
{
  "timestamp": "2026-07-04T12:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/jobs",
  "violations": [{ "field": "queueId", "message": "must not be null" }]
}
```
