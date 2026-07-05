# Design Decisions

## Architecture

The project is a monorepo with independent backend and frontend folders. The backend contains both REST APIs and an embedded worker runtime. Multiple backend instances can run at the same time; each instance registers as a worker when `WORKER_ENABLED=true`.

## Database Design

PostgreSQL is the source of truth for job state. The schema is normalized around users, organizations, projects, queues, retry policies, jobs, executions, logs, worker heartbeats, retry history, scheduled jobs, and DLQ entries.

Important indexes:

- `idx_jobs_claim` supports polling by status, availability, priority, and creation time.
- `idx_jobs_queue_status` supports queue health counts and dashboard filtering.
- `idx_worker_heartbeats_worker` supports worker history lookups.
- `idx_dlq_queue` supports DLQ inspection by queue.

Tenant-owned records cascade from organization to project to queue to jobs. Audit/observability rows cascade with their job, while worker references use `SET NULL` so execution history survives worker deletion.

## Atomic Claiming

Workers claim jobs with a single PostgreSQL statement:

```sql
WITH candidate AS (
  SELECT j.id
  FROM jobs j
  JOIN job_queues q ON q.id = j.queue_id
  WHERE j.status IN ('QUEUED', 'SCHEDULED')
    AND q.status = 'ACTIVE'
    AND j.available_at <= now()
    AND (
      SELECT count(1)
      FROM jobs active
      WHERE active.queue_id = j.queue_id
        AND active.status IN ('CLAIMED', 'RUNNING')
    ) < q.concurrency_limit
  ORDER BY q.priority DESC, j.priority DESC, j.available_at ASC, j.created_at ASC
  LIMIT 1
  FOR UPDATE OF j SKIP LOCKED
)
UPDATE jobs j
SET status = 'CLAIMED', locked_by = :workerId, locked_at = now(), heartbeat_at = now()
FROM candidate
WHERE j.id = candidate.id
RETURNING j.id;
```

Claiming one job per statement keeps queue concurrency checks accurate across workers. `SKIP LOCKED` prevents duplicate execution and avoids head-of-line blocking.

## Job Lifecycle

The implemented lifecycle is:

```text
QUEUED/SCHEDULED -> CLAIMED -> RUNNING -> COMPLETED
                                      -> SCHEDULED retry
                                      -> DEAD_LETTERED
```

Retries preserve the same job row, increment attempt count, append retry history, and set `available_at` to the next retry time. DLQ replay creates a new child job and links it from the DLQ entry.

## Retry Policies

Queue retry policies support:

- `FIXED`: always uses `initial_delay_seconds`.
- `LINEAR`: `initial_delay_seconds * failed_attempt_number`.
- `EXPONENTIAL`: `initial_delay_seconds * multiplier^(failed_attempt_number - 1)`.

`max_delay_seconds` caps delay when greater than zero.

## Worker Heartbeats

Each worker updates its row and appends `worker_heartbeats`. Leased jobs also receive heartbeat timestamps. A periodic recovery query returns stale `CLAIMED`/`RUNNING` jobs to `QUEUED` if their heartbeat exceeds the configured threshold.

## Executor Model

The default executor supports `echo`, `sleepMs`, controlled failure payloads, and HTTP jobs. This is intentionally small but real: product teams can replace `JobExecutor` with domain-specific handlers without changing scheduling semantics.

## Frontend

The React dashboard polls REST endpoints every five seconds. Polling is simpler than WebSockets for this assignment, works well for operational dashboards at this scale, and keeps the backend stateless.

## Trade-offs

- Queue concurrency is enforced at claim time using database state. This is reliable, though very high-throughput systems may later shard queue partitions.
- Recurring jobs create the next occurrence after successful completion. This avoids duplicate future rows but means a permanently failing recurring run stops until replayed or recreated.
- DLQ replay creates a new job rather than mutating the failed row, preserving forensic history.
