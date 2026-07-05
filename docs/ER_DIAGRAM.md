# ER Diagram

```mermaid
erDiagram
    APP_USERS ||--o{ ORGANIZATION_MEMBERS : belongs
    APP_USERS ||--o{ ORGANIZATIONS : creates
    ORGANIZATIONS ||--o{ ORGANIZATION_MEMBERS : has
    ORGANIZATIONS ||--o{ PROJECTS : owns
    PROJECTS ||--o{ JOB_QUEUES : has
    RETRY_POLICIES ||--o{ JOB_QUEUES : configures
    JOB_QUEUES ||--o{ JOBS : contains
    JOBS ||--o{ JOB_EXECUTIONS : records
    JOBS ||--o{ JOB_LOGS : emits
    JOBS ||--o{ RETRY_HISTORY : schedules
    JOBS ||--o| SCHEDULED_JOBS : schedule
    JOBS ||--o| DEAD_LETTER_QUEUE : dead_letters
    WORKERS ||--o{ JOBS : leases
    WORKERS ||--o{ JOB_EXECUTIONS : runs
    WORKERS ||--o{ WORKER_HEARTBEATS : reports
    JOB_EXECUTIONS ||--o{ JOB_LOGS : writes
    JOB_EXECUTIONS ||--o{ RETRY_HISTORY : caused
    JOB_EXECUTIONS ||--o| DEAD_LETTER_QUEUE : failed

    APP_USERS {
        uuid id PK
        varchar email UK
        varchar display_name
        varchar password_hash
        timestamptz created_at
        timestamptz updated_at
    }

    ORGANIZATIONS {
        uuid id PK
        varchar slug UK
        uuid created_by FK
    }

    PROJECTS {
        uuid id PK
        uuid organization_id FK
        varchar project_key
    }

    JOB_QUEUES {
        uuid id PK
        uuid project_id FK
        uuid retry_policy_id FK
        int priority
        int concurrency_limit
        varchar status
    }

    RETRY_POLICIES {
        uuid id PK
        varchar strategy
        int max_attempts
        int initial_delay_seconds
        int max_delay_seconds
        numeric multiplier
    }

    JOBS {
        uuid id PK
        uuid queue_id FK
        uuid parent_job_id FK
        uuid batch_id
        varchar type
        varchar status
        jsonb payload
        int priority
        varchar idempotency_key
        timestamptz available_at
        uuid locked_by FK
        int attempt_count
        int max_attempts
    }

    JOB_EXECUTIONS {
        uuid id PK
        uuid job_id FK
        uuid worker_id FK
        int attempt_number
        varchar status
        bigint duration_ms
    }

    WORKERS {
        uuid id PK
        varchar name
        varchar hostname
        varchar status
        int active_job_count
        timestamptz last_heartbeat_at
    }

    DEAD_LETTER_QUEUE {
        uuid id PK
        uuid job_id FK
        uuid queue_id FK
        uuid failed_execution_id FK
        text reason
        jsonb payload
        int retry_count
    }
```

See `backend/src/main/resources/db/migration/V1__init.sql` for full constraints, indexes, cascading behavior, and JSONB columns.
