# Architecture Diagram

```mermaid
flowchart LR
    User[Browser User] --> React[React Dashboard]
    React -->|JWT REST| API[Spring Boot REST API]
    API --> Auth[Auth and Tenant Services]
    API --> QueueSvc[Project, Queue, Job Services]
    API --> Metrics[Metrics Service]
    QueueSvc --> DB[(PostgreSQL)]
    Metrics --> DB
    Auth --> DB

    Worker[Embedded Worker Runtime] --> Claim[Atomic Claim Service]
    Worker --> Lifecycle[Execution Lifecycle Service]
    Worker --> Executor[Default Job Executor]
    Claim -->|FOR UPDATE SKIP LOCKED| DB
    Lifecycle --> DB
    Executor --> OptionalHTTP[External HTTP Targets]

    Worker --> Heartbeat[Heartbeat Scheduler]
    Heartbeat --> DB
    Worker --> Recovery[Stale Lease Recovery]
    Recovery --> DB

    DB --> Logs[Executions, Logs, Retry History, DLQ]
```

## Runtime Flow

1. Users authenticate and manage organizations, projects, queues, and jobs through the React dashboard.
2. Jobs are stored durably in PostgreSQL with queue-level retry and concurrency configuration.
3. Workers poll for capacity and claim one eligible job at a time using a single atomic SQL update.
4. Claimed jobs become running executions. Results, failures, retry decisions, and logs are committed transactionally.
5. Failed jobs are rescheduled using fixed, linear, or exponential backoff until attempts are exhausted.
6. Permanently failed jobs move to the dead letter queue and can be replayed from the dashboard/API.
7. Heartbeats update worker health and leased jobs. Stale leases are recovered back to queued state.
