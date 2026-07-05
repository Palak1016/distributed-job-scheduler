import type {
  AuthResponse,
  DashboardMetrics,
  DeadLetter,
  Job,
  JobExecution,
  JobLog,
  JobStatus,
  JobType,
  Page,
  Project,
  Queue,
  QueueStats,
  RetryStrategy,
  Worker
} from './types';

const TOKEN_KEY = 'scheduler.jwt';

export type ApiError = {
  status: number;
  message: string;
};

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearToken() {
  localStorage.removeItem(TOKEN_KEY);
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  headers.set('Content-Type', 'application/json');
  const token = getToken();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  const response = await fetch(path, { ...options, headers });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw {
      status: response.status,
      message: body?.message ?? response.statusText
    } satisfies ApiError;
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

export const api = {
  register(input: { email: string; displayName: string; password: string; organizationName?: string }) {
    return request<AuthResponse>('/api/auth/register', { method: 'POST', body: JSON.stringify(input) });
  },
  login(input: { email: string; password: string }) {
    return request<AuthResponse>('/api/auth/login', { method: 'POST', body: JSON.stringify(input) });
  },
  me() {
    return request<AuthResponse>('/api/auth/me');
  },
  projects(organizationId?: string) {
    const qs = organizationId ? `?organizationId=${organizationId}` : '';
    return request<Project[]>(`/api/projects${qs}`);
  },
  createProject(input: { organizationId: string; name: string; key: string; description?: string }) {
    return request<Project>('/api/projects', { method: 'POST', body: JSON.stringify(input) });
  },
  queues(projectId: string) {
    return request<Queue[]>(`/api/queues?projectId=${projectId}`);
  },
  createQueue(input: {
    projectId: string;
    name: string;
    description?: string;
    priority: number;
    concurrencyLimit: number;
    retryPolicy: {
      name: string;
      strategy: RetryStrategy;
      maxAttempts: number;
      initialDelaySeconds: number;
      maxDelaySeconds: number;
      multiplier: number;
    };
  }) {
    return request<Queue>('/api/queues', { method: 'POST', body: JSON.stringify(input) });
  },
  pauseQueue(queueId: string) {
    return request<Queue>(`/api/queues/${queueId}/pause`, { method: 'POST' });
  },
  resumeQueue(queueId: string) {
    return request<Queue>(`/api/queues/${queueId}/resume`, { method: 'POST' });
  },
  queueStats(queueId: string) {
    return request<QueueStats>(`/api/queues/${queueId}/stats`);
  },
  jobs(params: { queueId?: string; status?: JobStatus; page?: number; size?: number }) {
    const qs = new URLSearchParams();
    if (params.queueId) qs.set('queueId', params.queueId);
    if (params.status) qs.set('status', params.status);
    qs.set('page', String(params.page ?? 0));
    qs.set('size', String(params.size ?? 25));
    return request<Page<Job>>(`/api/jobs?${qs.toString()}`);
  },
  createJob(input: {
    queueId: string;
    type: JobType;
    payload: Record<string, unknown>;
    priority: number;
    idempotencyKey?: string;
    scheduledAt?: string;
    delaySeconds?: number;
    cronExpression?: string;
  }) {
    return request<Job>('/api/jobs', { method: 'POST', body: JSON.stringify(input) });
  },
  createBatch(input: { queueId: string; payloads: Record<string, unknown>[]; priority: number }) {
    return request<{ batchId: string; jobs: Job[] }>('/api/jobs/batch', { method: 'POST', body: JSON.stringify(input) });
  },
  cancelJob(jobId: string) {
    return request<Job>(`/api/jobs/${jobId}/cancel`, { method: 'POST' });
  },
  retryJob(jobId: string) {
    return request<{ job: Job }>(`/api/jobs/${jobId}/retry`, { method: 'POST' });
  },
  executions(jobId: string) {
    return request<Page<JobExecution>>(`/api/jobs/${jobId}/executions?size=10`);
  },
  logs(jobId: string) {
    return request<Page<JobLog>>(`/api/jobs/${jobId}/logs?size=30`);
  },
  deadLetters(queueId: string) {
    return request<Page<DeadLetter>>(`/api/dead-letter?queueId=${queueId}&size=25`);
  },
  replayDeadLetter(entryId: string) {
    return request<{ job: Job }>(`/api/dead-letter/${entryId}/replay`, { method: 'POST' });
  },
  workers() {
    return request<Worker[]>('/api/workers');
  },
  metrics() {
    return request<DashboardMetrics>('/api/metrics/dashboard');
  }
};
