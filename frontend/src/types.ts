export type Organization = {
  id: string;
  name: string;
  slug: string;
  role: string;
};

export type User = {
  id: string;
  email: string;
  displayName: string;
};

export type AuthResponse = {
  token: string;
  user: User;
  organizations: Organization[];
};

export type Project = {
  id: string;
  organizationId: string;
  name: string;
  key: string;
  description?: string;
  createdAt: string;
  updatedAt: string;
};

export type RetryStrategy = 'FIXED' | 'LINEAR' | 'EXPONENTIAL';
export type QueueStatus = 'ACTIVE' | 'PAUSED';
export type JobType = 'IMMEDIATE' | 'DELAYED' | 'SCHEDULED' | 'RECURRING' | 'BATCH';
export type JobStatus = 'QUEUED' | 'SCHEDULED' | 'CLAIMED' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'DEAD_LETTERED' | 'CANCELLED';
export type WorkerStatus = 'STARTING' | 'ONLINE' | 'DRAINING' | 'OFFLINE';

export type RetryPolicy = {
  id: string;
  name: string;
  strategy: RetryStrategy;
  maxAttempts: number;
  initialDelaySeconds: number;
  maxDelaySeconds: number;
  multiplier: number;
};

export type Queue = {
  id: string;
  projectId: string;
  name: string;
  description?: string;
  priority: number;
  concurrencyLimit: number;
  status: QueueStatus;
  retryPolicy: RetryPolicy;
  createdAt: string;
  updatedAt: string;
};

export type QueueStats = {
  queueId: string;
  queued: number;
  scheduled: number;
  running: number;
  completed: number;
  failed: number;
  deadLettered: number;
  cancelled: number;
};

export type Job = {
  id: string;
  queueId: string;
  batchId?: string;
  type: JobType;
  status: JobStatus;
  payload: Record<string, unknown>;
  priority: number;
  idempotencyKey?: string;
  cronExpression?: string;
  scheduledAt?: string;
  availableAt: string;
  lockedBy?: string;
  attemptCount: number;
  maxAttempts: number;
  lastError?: string;
  createdAt: string;
  updatedAt: string;
};

export type JobExecution = {
  id: string;
  jobId: string;
  workerId?: string;
  attemptNumber: number;
  status: 'RUNNING' | 'SUCCEEDED' | 'FAILED';
  startedAt: string;
  finishedAt?: string;
  durationMs?: number;
  resultPayload?: Record<string, unknown>;
  errorMessage?: string;
  errorType?: string;
};

export type JobLog = {
  id: string;
  jobId: string;
  executionId?: string;
  level: string;
  message: string;
  metadata: Record<string, unknown>;
  createdAt: string;
};

export type DeadLetter = {
  id: string;
  jobId: string;
  queueId: string;
  failedExecutionId?: string;
  reason: string;
  payload: Record<string, unknown>;
  failedAt: string;
  retryCount: number;
  replayedAt?: string;
  replayedJobId?: string;
};

export type Worker = {
  id: string;
  name: string;
  hostname: string;
  processId?: string;
  status: WorkerStatus;
  activeJobCount: number;
  capacity: number;
  metadata: Record<string, unknown>;
  startedAt: string;
  lastHeartbeatAt: string;
};

export type QueueMetric = {
  queueId: string;
  queueName: string;
  queued: number;
  running: number;
  completed: number;
  failed: number;
  deadLettered: number;
};

export type DashboardMetrics = {
  projects: number;
  queues: number;
  jobs: number;
  queuedJobs: number;
  runningJobs: number;
  completedJobs: number;
  deadLetteredJobs: number;
  onlineWorkers: number;
  successRate: number;
  queueMetrics: QueueMetric[];
  generatedAt: string;
};

export type Page<T> = {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
};
