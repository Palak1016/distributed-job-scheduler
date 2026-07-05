import {
  Activity,
  Briefcase,
  ClipboardList,
  Database,
  ListFilter,
  LogOut,
  Pause,
  Play,
  Plus,
  RefreshCw,
  RotateCcw,
  Send,
  Server,
  ShieldCheck,
  TerminalSquare
} from 'lucide-react';
import { FormEvent, useEffect, useMemo, useState } from 'react';
import { api, clearToken, getToken, setToken, type ApiError } from './api';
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

type View = 'overview' | 'queues' | 'jobs' | 'workers' | 'dead-letter';

const jobStatuses: Array<JobStatus | ''> = ['', 'QUEUED', 'SCHEDULED', 'CLAIMED', 'RUNNING', 'COMPLETED', 'DEAD_LETTERED', 'CANCELLED'];
const jobTypes: JobType[] = ['IMMEDIATE', 'DELAYED', 'SCHEDULED', 'RECURRING'];
const retryStrategies: RetryStrategy[] = ['FIXED', 'LINEAR', 'EXPONENTIAL'];

export default function App() {
  const [auth, setAuth] = useState<AuthResponse | null>(null);
  const [view, setView] = useState<View>('overview');
  const [projects, setProjects] = useState<Project[]>([]);
  const [queues, setQueues] = useState<Queue[]>([]);
  const [metrics, setMetrics] = useState<DashboardMetrics | null>(null);
  const [workers, setWorkers] = useState<Worker[]>([]);
  const [jobs, setJobs] = useState<Page<Job> | null>(null);
  const [deadLetters, setDeadLetters] = useState<Page<DeadLetter> | null>(null);
  const [selectedProjectId, setSelectedProjectId] = useState('');
  const [selectedQueueId, setSelectedQueueId] = useState('');
  const [statusFilter, setStatusFilter] = useState<JobStatus | ''>('');
  const [selectedJob, setSelectedJob] = useState<Job | null>(null);
  const [executions, setExecutions] = useState<JobExecution[]>([]);
  const [logs, setLogs] = useState<JobLog[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const selectedProject = projects.find((project) => project.id === selectedProjectId);
  const selectedQueue = queues.find((queue) => queue.id === selectedQueueId);

  useEffect(() => {
    if (!getToken()) return;
    api.me()
      .then(setAuth)
      .catch(() => clearToken());
  }, []);

  useEffect(() => {
    if (!auth) return;
    loadProjects();
    loadLive();
  }, [auth]);

  useEffect(() => {
    if (!selectedProjectId) {
      setQueues([]);
      return;
    }
    api.queues(selectedProjectId)
      .then((data) => {
        setQueues(data);
        setSelectedQueueId((current) => current || data[0]?.id || '');
      })
      .catch(handleError);
  }, [selectedProjectId]);

  useEffect(() => {
    if (!auth) return;
    loadJobs();
    loadDeadLetters();
  }, [auth, selectedQueueId, statusFilter]);

  useEffect(() => {
    if (!auth) return;
    const timer = window.setInterval(() => {
      loadLive();
      loadJobs();
      loadDeadLetters();
      if (selectedJob) loadJobDetails(selectedJob);
    }, 5000);
    return () => window.clearInterval(timer);
  }, [auth, selectedQueueId, statusFilter, selectedJob?.id]);

  async function loadProjects() {
    const data = await api.projects().catch(handleError);
    if (!data) return;
    setProjects(data);
    setSelectedProjectId((current) => current || data[0]?.id || '');
  }

  async function loadLive() {
    const [metricsData, workerData] = await Promise.all([
      api.metrics().catch(handleError),
      api.workers().catch(handleError)
    ]);
    if (metricsData) setMetrics(metricsData);
    if (workerData) setWorkers(workerData);
  }

  async function loadJobs() {
    const data = await api.jobs({
      queueId: selectedQueueId || undefined,
      status: statusFilter || undefined,
      size: 25
    }).catch(handleError);
    if (data) setJobs(data);
  }

  async function loadDeadLetters() {
    if (!selectedQueueId) {
      setDeadLetters(null);
      return;
    }
    const data = await api.deadLetters(selectedQueueId).catch(handleError);
    if (data) setDeadLetters(data);
  }

  async function loadJobDetails(job: Job) {
    setSelectedJob(job);
    const [executionPage, logPage] = await Promise.all([
      api.executions(job.id).catch(handleError),
      api.logs(job.id).catch(handleError)
    ]);
    if (executionPage) setExecutions(executionPage.content);
    if (logPage) setLogs(logPage.content);
  }

  async function refresh() {
    setBusy(true);
    await Promise.all([loadProjects(), loadLive(), loadJobs(), loadDeadLetters()]);
    setBusy(false);
  }

  function logout() {
    clearToken();
    setAuth(null);
    setProjects([]);
    setQueues([]);
    setJobs(null);
  }

  function handleError(error: unknown) {
    const apiError = error as ApiError;
    setError(apiError.message || 'Request failed');
    window.setTimeout(() => setError(''), 4500);
  }

  if (!auth) {
    return (
      <>
        <AuthScreen onAuth={setAuth} onError={handleError} />
        {error && <div className="toast">{error}</div>}
      </>
    );
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <ShieldCheck size={24} />
          <span>Scheduler</span>
        </div>
        <nav>
          <NavButton icon={<Activity size={18} />} label="Overview" active={view === 'overview'} onClick={() => setView('overview')} />
          <NavButton icon={<Database size={18} />} label="Queues" active={view === 'queues'} onClick={() => setView('queues')} />
          <NavButton icon={<ClipboardList size={18} />} label="Jobs" active={view === 'jobs'} onClick={() => setView('jobs')} />
          <NavButton icon={<Server size={18} />} label="Workers" active={view === 'workers'} onClick={() => setView('workers')} />
          <NavButton icon={<TerminalSquare size={18} />} label="DLQ" active={view === 'dead-letter'} onClick={() => setView('dead-letter')} />
        </nav>
      </aside>

      <main className="main">
        <header className="topbar">
          <div>
            <p className="eyebrow">{auth.user.displayName}</p>
            <h1>{selectedProject?.name || 'Distributed Job Scheduler'}</h1>
          </div>
          <div className="topbar-actions">
            <select value={selectedProjectId} onChange={(event) => setSelectedProjectId(event.target.value)}>
              <option value="">Project</option>
              {projects.map((project) => (
                <option key={project.id} value={project.id}>{project.name}</option>
              ))}
            </select>
            <select value={selectedQueueId} onChange={(event) => setSelectedQueueId(event.target.value)}>
              <option value="">All queues</option>
              {queues.map((queue) => (
                <option key={queue.id} value={queue.id}>{queue.name}</option>
              ))}
            </select>
            <IconButton title="Refresh" onClick={refresh} disabled={busy}>
              <RefreshCw size={17} />
            </IconButton>
            <IconButton title="Log out" onClick={logout}>
              <LogOut size={17} />
            </IconButton>
          </div>
        </header>

        {error && <div className="toast">{error}</div>}

        {view === 'overview' && <Overview metrics={metrics} queues={queues} workers={workers} />}
        {view === 'queues' && (
          <QueuesPanel
            auth={auth}
            projects={projects}
            queues={queues}
            selectedProjectId={selectedProjectId}
            onProjectCreated={loadProjects}
            onQueueCreated={async () => {
              if (selectedProjectId) setQueues(await api.queues(selectedProjectId));
              await loadLive();
            }}
            onQueueAction={async () => {
              if (selectedProjectId) setQueues(await api.queues(selectedProjectId));
              await loadLive();
            }}
            onError={handleError}
          />
        )}
        {view === 'jobs' && (
          <JobsPanel
            queues={queues}
            jobs={jobs?.content || []}
            selectedQueueId={selectedQueueId}
            statusFilter={statusFilter}
            selectedJob={selectedJob}
            executions={executions}
            logs={logs}
            onQueueChange={setSelectedQueueId}
            onStatusChange={setStatusFilter}
            onCreated={async () => { await loadJobs(); await loadLive(); }}
            onSelectJob={loadJobDetails}
            onAction={async () => { await loadJobs(); await loadLive(); await loadDeadLetters(); }}
            onError={handleError}
          />
        )}
        {view === 'workers' && <WorkersPanel workers={workers} />}
        {view === 'dead-letter' && (
          <DeadLetterPanel
            queue={selectedQueue}
            entries={deadLetters?.content || []}
            onReplay={async (entryId) => {
              await api.replayDeadLetter(entryId);
              await loadDeadLetters();
              await loadJobs();
            }}
            onError={handleError}
          />
        )}
      </main>
    </div>
  );
}

function AuthScreen({ onAuth, onError }: { onAuth: (auth: AuthResponse) => void; onError: (error: unknown) => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('demo@example.com');
  const [displayName, setDisplayName] = useState('Demo User');
  const [organizationName, setOrganizationName] = useState('Demo Workspace');
  const [password, setPassword] = useState('password123');
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    try {
      const response = mode === 'login'
        ? await api.login({ email, password })
        : await api.register({ email, displayName, password, organizationName });
      setToken(response.token);
      onAuth(response);
    } catch (error) {
      onError(error);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-screen">
      <form className="auth-box" onSubmit={submit}>
        <div className="brand auth-brand">
          <ShieldCheck size={26} />
          <span>Scheduler</span>
        </div>
        <div className="segmented">
          <button type="button" className={mode === 'login' ? 'active' : ''} onClick={() => setMode('login')}>Login</button>
          <button type="button" className={mode === 'register' ? 'active' : ''} onClick={() => setMode('register')}>Register</button>
        </div>
        <label>Email<input value={email} onChange={(event) => setEmail(event.target.value)} /></label>
        {mode === 'register' && (
          <>
            <label>Name<input value={displayName} onChange={(event) => setDisplayName(event.target.value)} /></label>
            <label>Organization<input value={organizationName} onChange={(event) => setOrganizationName(event.target.value)} /></label>
          </>
        )}
        <label>Password<input type="password" value={password} onChange={(event) => setPassword(event.target.value)} /></label>
        <button className="primary" disabled={busy}>
          <Send size={16} />
          {mode === 'login' ? 'Login' : 'Register'}
        </button>
      </form>
    </main>
  );
}

function Overview({ metrics, queues, workers }: { metrics: DashboardMetrics | null; queues: Queue[]; workers: Worker[] }) {
  return (
    <section className="stack">
      <div className="stat-grid">
        <Stat label="Queues" value={metrics?.queues ?? queues.length} tone="blue" />
        <Stat label="Queued" value={metrics?.queuedJobs ?? 0} tone="amber" />
        <Stat label="Running" value={metrics?.runningJobs ?? 0} tone="green" />
        <Stat label="DLQ" value={metrics?.deadLetteredJobs ?? 0} tone="red" />
        <Stat label="Workers" value={metrics?.onlineWorkers ?? workers.filter((worker) => worker.status === 'ONLINE').length} tone="teal" />
        <Stat label="Success" value={`${Math.round((metrics?.successRate ?? 1) * 100)}%`} tone="slate" />
      </div>
      <section className="panel">
        <div className="section-title">
          <h2>Throughput</h2>
          <span>{metrics?.generatedAt ? formatTime(metrics.generatedAt) : ''}</span>
        </div>
        <div className="metric-list">
          {(metrics?.queueMetrics || []).map((metric) => (
            <div className="metric-row" key={metric.queueId}>
              <span>{metric.queueName}</span>
              <div className="bar-track">
                <i className="bar queued" style={{ width: `${barWidth(metric.queued, metric)}%` }} />
                <i className="bar running" style={{ width: `${barWidth(metric.running, metric)}%` }} />
                <i className="bar completed" style={{ width: `${barWidth(metric.completed, metric)}%` }} />
                <i className="bar failed" style={{ width: `${barWidth(metric.deadLettered + metric.failed, metric)}%` }} />
              </div>
              <strong>{metric.completed}</strong>
            </div>
          ))}
        </div>
      </section>
    </section>
  );
}

function QueuesPanel(props: {
  auth: AuthResponse;
  projects: Project[];
  queues: Queue[];
  selectedProjectId: string;
  onProjectCreated: () => Promise<void>;
  onQueueCreated: () => Promise<void>;
  onQueueAction: () => Promise<void>;
  onError: (error: unknown) => void;
}) {
  const [projectName, setProjectName] = useState('');
  const [projectKey, setProjectKey] = useState('');
  const [queueName, setQueueName] = useState('default');
  const [concurrency, setConcurrency] = useState(3);
  const [priority, setPriority] = useState(0);
  const [strategy, setStrategy] = useState<RetryStrategy>('EXPONENTIAL');
  const [maxAttempts, setMaxAttempts] = useState(5);
  const [initialDelay, setInitialDelay] = useState(5);
  const [maxDelay, setMaxDelay] = useState(300);
  const [stats, setStats] = useState<Record<string, QueueStats>>({});

  useEffect(() => {
    Promise.all(props.queues.map((queue) => api.queueStats(queue.id).then((data) => [queue.id, data] as const).catch(() => null)))
      .then((pairs) => setStats(Object.fromEntries(pairs.filter(Boolean) as Array<[string, QueueStats]>)));
  }, [props.queues]);

  async function createProject(event: FormEvent) {
    event.preventDefault();
    const organizationId = props.auth.organizations[0]?.id;
    if (!organizationId) return;
    try {
      await api.createProject({ organizationId, name: projectName, key: projectKey || projectName.toLowerCase().replace(/[^a-z0-9]+/g, '-') });
      setProjectName('');
      setProjectKey('');
      await props.onProjectCreated();
    } catch (error) {
      props.onError(error);
    }
  }

  async function createQueue(event: FormEvent) {
    event.preventDefault();
    if (!props.selectedProjectId) return;
    try {
      await api.createQueue({
        projectId: props.selectedProjectId,
        name: queueName,
        priority,
        concurrencyLimit: concurrency,
        retryPolicy: {
          name: `${queueName}-retry`,
          strategy,
          maxAttempts,
          initialDelaySeconds: initialDelay,
          maxDelaySeconds: maxDelay,
          multiplier: 2
        }
      });
      await props.onQueueCreated();
    } catch (error) {
      props.onError(error);
    }
  }

  return (
    <section className="grid-two">
      <div className="stack">
        <form className="panel form-grid" onSubmit={createProject}>
          <div className="section-title"><h2>Project</h2></div>
          <label>Name<input value={projectName} onChange={(event) => setProjectName(event.target.value)} /></label>
          <label>Key<input value={projectKey} onChange={(event) => setProjectKey(event.target.value)} /></label>
          <button className="primary"><Plus size={16} />Create</button>
        </form>
        <form className="panel form-grid" onSubmit={createQueue}>
          <div className="section-title"><h2>Queue</h2></div>
          <label>Name<input value={queueName} onChange={(event) => setQueueName(event.target.value)} /></label>
          <div className="inline-fields">
            <label>Concurrency<input type="number" min={1} value={concurrency} onChange={(event) => setConcurrency(Number(event.target.value))} /></label>
            <label>Priority<input type="number" value={priority} onChange={(event) => setPriority(Number(event.target.value))} /></label>
          </div>
          <label>Strategy<select value={strategy} onChange={(event) => setStrategy(event.target.value as RetryStrategy)}>
            {retryStrategies.map((item) => <option key={item}>{item}</option>)}
          </select></label>
          <div className="inline-fields">
            <label>Attempts<input type="number" min={1} value={maxAttempts} onChange={(event) => setMaxAttempts(Number(event.target.value))} /></label>
            <label>Initial<input type="number" min={0} value={initialDelay} onChange={(event) => setInitialDelay(Number(event.target.value))} /></label>
            <label>Max<input type="number" min={0} value={maxDelay} onChange={(event) => setMaxDelay(Number(event.target.value))} /></label>
          </div>
          <button className="primary"><Plus size={16} />Create</button>
        </form>
      </div>
      <div className="panel">
        <div className="section-title"><h2>Queues</h2><span>{props.queues.length}</span></div>
        <div className="queue-list">
          {props.queues.map((queue) => (
            <article className="queue-item" key={queue.id}>
              <div>
                <h3>{queue.name}</h3>
                <p>{queue.retryPolicy.strategy} · {queue.retryPolicy.maxAttempts} attempts · concurrency {queue.concurrencyLimit}</p>
              </div>
              <StatusPill value={queue.status} />
              <div className="mini-stats">
                <span>Q {stats[queue.id]?.queued ?? 0}</span>
                <span>R {stats[queue.id]?.running ?? 0}</span>
                <span>D {stats[queue.id]?.deadLettered ?? 0}</span>
              </div>
              <IconButton title={queue.status === 'ACTIVE' ? 'Pause' : 'Resume'} onClick={async () => {
                queue.status === 'ACTIVE' ? await api.pauseQueue(queue.id) : await api.resumeQueue(queue.id);
                await props.onQueueAction();
              }}>
                {queue.status === 'ACTIVE' ? <Pause size={16} /> : <Play size={16} />}
              </IconButton>
            </article>
          ))}
        </div>
      </div>
    </section>
  );
}

function JobsPanel(props: {
  queues: Queue[];
  jobs: Job[];
  selectedQueueId: string;
  statusFilter: JobStatus | '';
  selectedJob: Job | null;
  executions: JobExecution[];
  logs: JobLog[];
  onQueueChange: (queueId: string) => void;
  onStatusChange: (status: JobStatus | '') => void;
  onCreated: () => Promise<void>;
  onSelectJob: (job: Job) => Promise<void>;
  onAction: () => Promise<void>;
  onError: (error: unknown) => void;
}) {
  const [type, setType] = useState<JobType>('IMMEDIATE');
  const [priority, setPriority] = useState(0);
  const [payload, setPayload] = useState('{"kind":"echo","message":"hello"}');
  const [idempotencyKey, setIdempotencyKey] = useState('');
  const [delaySeconds, setDelaySeconds] = useState(30);
  const [scheduledAt, setScheduledAt] = useState('');
  const [cronExpression, setCronExpression] = useState('0 */5 * * * *');
  const [batchMode, setBatchMode] = useState(false);

  async function createJob(event: FormEvent) {
    event.preventDefault();
    if (!props.selectedQueueId) return;
    try {
      if (batchMode) {
        const parsed = JSON.parse(payload);
        const payloads = Array.isArray(parsed) ? parsed : [parsed];
        await api.createBatch({ queueId: props.selectedQueueId, payloads, priority });
      } else {
        await api.createJob({
          queueId: props.selectedQueueId,
          type,
          payload: JSON.parse(payload),
          priority,
          idempotencyKey: idempotencyKey || undefined,
          delaySeconds: type === 'DELAYED' ? delaySeconds : undefined,
          scheduledAt: type === 'SCHEDULED' && scheduledAt ? new Date(scheduledAt).toISOString() : undefined,
          cronExpression: type === 'RECURRING' ? cronExpression : undefined
        });
      }
      await props.onCreated();
    } catch (error) {
      props.onError(error);
    }
  }

  return (
    <section className="grid-two wide-left">
      <div className="stack">
        <form className="panel form-grid" onSubmit={createJob}>
          <div className="section-title">
            <h2>Create Job</h2>
            <label className="toggle"><input type="checkbox" checked={batchMode} onChange={(event) => setBatchMode(event.target.checked)} />Batch</label>
          </div>
          <label>Queue<select value={props.selectedQueueId} onChange={(event) => props.onQueueChange(event.target.value)}>
            <option value="">Queue</option>
            {props.queues.map((queue) => <option key={queue.id} value={queue.id}>{queue.name}</option>)}
          </select></label>
          {!batchMode && <label>Type<select value={type} onChange={(event) => setType(event.target.value as JobType)}>
            {jobTypes.map((item) => <option key={item}>{item}</option>)}
          </select></label>}
          <div className="inline-fields">
            <label>Priority<input type="number" value={priority} onChange={(event) => setPriority(Number(event.target.value))} /></label>
            {!batchMode && <label>Idempotency<input value={idempotencyKey} onChange={(event) => setIdempotencyKey(event.target.value)} /></label>}
          </div>
          {type === 'DELAYED' && !batchMode && <label>Delay seconds<input type="number" min={0} value={delaySeconds} onChange={(event) => setDelaySeconds(Number(event.target.value))} /></label>}
          {type === 'SCHEDULED' && !batchMode && <label>Run at<input type="datetime-local" value={scheduledAt} onChange={(event) => setScheduledAt(event.target.value)} /></label>}
          {type === 'RECURRING' && !batchMode && <label>Cron<input value={cronExpression} onChange={(event) => setCronExpression(event.target.value)} /></label>}
          <label>Payload<textarea value={payload} onChange={(event) => setPayload(event.target.value)} rows={batchMode ? 8 : 6} /></label>
          <button className="primary"><Send size={16} />Submit</button>
        </form>
        <section className="panel">
          <div className="section-title"><h2>Details</h2><span>{props.selectedJob?.status || ''}</span></div>
          {props.selectedJob ? (
            <div className="details">
              <code>{props.selectedJob.id}</code>
              <pre>{JSON.stringify(props.selectedJob.payload, null, 2)}</pre>
              <h3>Executions</h3>
              {props.executions.map((execution) => (
                <p key={execution.id}><StatusPill value={execution.status} /> attempt {execution.attemptNumber} · {execution.durationMs ?? 0}ms</p>
              ))}
              <h3>Logs</h3>
              {props.logs.map((log) => (
                <p key={log.id}><strong>{log.level}</strong> {log.message} <small>{formatTime(log.createdAt)}</small></p>
              ))}
            </div>
          ) : <p className="muted">Select a job</p>}
        </section>
      </div>
      <section className="panel">
        <div className="section-title">
          <h2>Jobs</h2>
          <select value={props.statusFilter} onChange={(event) => props.onStatusChange(event.target.value as JobStatus | '')}>
            {jobStatuses.map((status) => <option key={status || 'all'} value={status}>{status || 'ALL'}</option>)}
          </select>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Status</th><th>Type</th><th>Attempts</th><th>Available</th><th></th></tr>
            </thead>
            <tbody>
              {props.jobs.map((job) => (
                <tr key={job.id} onClick={() => props.onSelectJob(job)}>
                  <td><StatusPill value={job.status} /></td>
                  <td>{job.type}</td>
                  <td>{job.attemptCount}/{job.maxAttempts}</td>
                  <td>{formatTime(job.availableAt)}</td>
                  <td className="row-actions">
                    {(job.status === 'QUEUED' || job.status === 'SCHEDULED') && (
                      <IconButton title="Cancel" onClick={async (event) => { event.stopPropagation(); await api.cancelJob(job.id); await props.onAction(); }}>
                        <Pause size={15} />
                      </IconButton>
                    )}
                    {['FAILED', 'DEAD_LETTERED', 'CANCELLED'].includes(job.status) && (
                      <IconButton title="Retry" onClick={async (event) => { event.stopPropagation(); await api.retryJob(job.id); await props.onAction(); }}>
                        <RotateCcw size={15} />
                      </IconButton>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </section>
  );
}

function WorkersPanel({ workers }: { workers: Worker[] }) {
  return (
    <section className="panel">
      <div className="section-title"><h2>Workers</h2><span>{workers.length}</span></div>
      <div className="worker-grid">
        {workers.map((worker) => (
          <article className="worker-card" key={worker.id}>
            <div className="worker-head">
              <Server size={18} />
              <h3>{worker.name}</h3>
              <StatusPill value={worker.status} />
            </div>
            <p>{worker.hostname}</p>
            <div className="capacity"><span style={{ width: `${Math.min(100, (worker.activeJobCount / Math.max(1, worker.capacity)) * 100)}%` }} /></div>
            <small>{worker.activeJobCount}/{worker.capacity} · {formatTime(worker.lastHeartbeatAt)}</small>
          </article>
        ))}
      </div>
    </section>
  );
}

function DeadLetterPanel({ queue, entries, onReplay, onError }: {
  queue?: Queue;
  entries: DeadLetter[];
  onReplay: (entryId: string) => Promise<void>;
  onError: (error: unknown) => void;
}) {
  return (
    <section className="panel">
      <div className="section-title"><h2>Dead Letter Queue</h2><span>{queue?.name || 'Queue'}</span></div>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Failed</th><th>Retries</th><th>Reason</th><th></th></tr></thead>
          <tbody>
            {entries.map((entry) => (
              <tr key={entry.id}>
                <td>{formatTime(entry.failedAt)}</td>
                <td>{entry.retryCount}</td>
                <td className="truncate">{entry.reason}</td>
                <td>
                  <IconButton title="Replay" onClick={async () => {
                    try {
                      await onReplay(entry.id);
                    } catch (error) {
                      onError(error);
                    }
                  }}>
                    <RotateCcw size={15} />
                  </IconButton>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

function NavButton({ icon, label, active, onClick }: { icon: React.ReactNode; label: string; active: boolean; onClick: () => void }) {
  return <button className={active ? 'nav-button active' : 'nav-button'} onClick={onClick}>{icon}<span>{label}</span></button>;
}

function IconButton(props: React.ButtonHTMLAttributes<HTMLButtonElement> & { title: string }) {
  return <button {...props} className={`icon-button ${props.className || ''}`} aria-label={props.title} title={props.title}>{props.children}</button>;
}

function Stat({ label, value, tone }: { label: string; value: string | number; tone: string }) {
  return <article className={`stat ${tone}`}><span>{label}</span><strong>{value}</strong></article>;
}

function StatusPill({ value }: { value: string }) {
  return <span className={`pill ${value.toLowerCase().replaceAll('_', '-')}`}>{value}</span>;
}

function formatTime(value?: string) {
  if (!value) return '';
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  }).format(new Date(value));
}

function barWidth(value: number, metric: { queued: number; running: number; completed: number; failed: number; deadLettered: number }) {
  const total = Math.max(1, metric.queued + metric.running + metric.completed + metric.failed + metric.deadLettered);
  return Math.max(4, (value / total) * 100);
}
