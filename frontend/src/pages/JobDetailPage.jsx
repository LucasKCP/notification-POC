import { useQuery } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/api';

export default function JobDetailPage() {
  const { jobId } = useParams();
  const auth = useAuth();
  const [filters, setFilters] = useState({ status: '', channel: '' });

  const detailQuery = useQuery({
    queryKey: ['job', auth.selectedTenantId, jobId],
    queryFn: () =>
      apiRequest(`/api/jobs/${jobId}`, {
        token: auth.token,
        tenantId: auth.selectedTenantId,
      }),
    enabled: Boolean(auth.token && auth.selectedTenantId && jobId),
  });

  const tasksPath = useMemo(() => {
    const params = new URLSearchParams({ page: '0', size: '20' });
    if (filters.status) {
      params.set('status', filters.status);
    }
    if (filters.channel) {
      params.set('channel', filters.channel);
    }
    return `/api/jobs/${jobId}/tasks?${params.toString()}`;
  }, [filters.channel, filters.status, jobId]);

  const tasksQuery = useQuery({
    queryKey: ['jobTasks', auth.selectedTenantId, jobId, filters],
    queryFn: () =>
      apiRequest(tasksPath, {
        token: auth.token,
        tenantId: auth.selectedTenantId,
      }),
    enabled: Boolean(auth.token && auth.selectedTenantId && jobId),
  });

  const job = detailQuery.data;

  return (
    <section className="page">
      <header className="page-header align-start">
        <div>
          <p className="eyebrow">Job detail</p>
          <h2>{job?.campaignName ?? 'Loading...'}</h2>
          <p className="muted">{job?.title}</p>
        </div>
        {job ? <StatusBadge value={job.status} /> : null}
      </header>

      <div className="summary-grid">
        <div className="summary-card">
          <span>Total</span>
          <strong>{job?.totalCount ?? 0}</strong>
        </div>
        <div className="summary-card">
          <span>Sent</span>
          <strong>{job?.sentCount ?? 0}</strong>
        </div>
        <div className="summary-card">
          <span>Failed</span>
          <strong>{job?.failedCount ?? 0}</strong>
        </div>
        <div className="summary-card">
          <span>Retry</span>
          <strong>{job?.retryCount ?? 0}</strong>
        </div>
      </div>

      <div className="detail-grid">
        <article className="panel">
          <h3>Metadata</h3>
          <dl className="meta-list">
            <div>
              <dt>Requested by</dt>
              <dd>{job?.requestedBy ?? '-'}</dd>
            </div>
            <div>
              <dt>Scheduled at</dt>
              <dd>{job ? new Date(job.scheduledAt).toLocaleString() : '-'}</dd>
            </div>
            <div>
              <dt>Channels</dt>
              <dd>{job?.channels?.join(', ') ?? '-'}</dd>
            </div>
            <div>
              <dt>Audience</dt>
              <dd>{job?.audienceType ?? '-'}</dd>
            </div>
          </dl>
          <p className="message-preview">{job?.body}</p>
        </article>

        <article className="panel">
          <h3>Per-channel summary</h3>
          <div className="channel-list">
            {job?.channelSummaries?.map((summary) => (
              <div key={summary.channel} className="channel-card">
                <strong>{summary.channel}</strong>
                <span>Total {summary.totalCount}</span>
                <span>Sent {summary.sentCount}</span>
                <span>Failed {summary.failedCount}</span>
                <span>Retry {summary.retryCount}</span>
              </div>
            ))}
          </div>
        </article>
      </div>

      <div className="table-card">
        <div className="table-toolbar">
          <h3>Delivery tasks</h3>
          <div className="toolbar-fields">
            <select
              className="input"
              value={filters.status}
              onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))}
            >
              <option value="">All statuses</option>
              <option value="PENDING">PENDING</option>
              <option value="PROCESSING">PROCESSING</option>
              <option value="SENT">SENT</option>
              <option value="FAILED">FAILED</option>
              <option value="RETRY">RETRY</option>
            </select>
            <select
              className="input"
              value={filters.channel}
              onChange={(event) => setFilters((current) => ({ ...current, channel: event.target.value }))}
            >
              <option value="">All channels</option>
              <option value="PUSH">PUSH</option>
              <option value="EMAIL">EMAIL</option>
              <option value="SMS">SMS</option>
            </select>
          </div>
        </div>

        <table>
          <thead>
            <tr>
              <th>User</th>
              <th>Channel</th>
              <th>Status</th>
              <th>Destination</th>
              <th>Retries</th>
              <th>Last error</th>
            </tr>
          </thead>
          <tbody>
            {tasksQuery.data?.content?.map((task) => (
              <tr key={task.id}>
                <td>{task.userId}</td>
                <td>{task.channel}</td>
                <td>
                  <StatusBadge value={task.status} />
                </td>
                <td>{task.destination}</td>
                <td>{task.retryCount}</td>
                <td>{task.lastErrorMessage ?? '-'}</td>
              </tr>
            ))}
            {!tasksQuery.data?.content?.length ? (
              <tr>
                <td colSpan="6" className="empty-state-cell">
                  No tasks found for the selected filters.
                </td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
    </section>
  );
}
