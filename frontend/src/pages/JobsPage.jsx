import { useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import StatusBadge from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/api';

export default function JobsPage() {
  const auth = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const page = Number(searchParams.get('page') ?? 0);

  const jobsQuery = useQuery({
    queryKey: ['jobs', auth.selectedTenantId, page],
    queryFn: () =>
      apiRequest(`/api/jobs?page=${page}&size=10`, {
        token: auth.token,
        tenantId: auth.selectedTenantId,
      }),
    enabled: Boolean(auth.token && auth.selectedTenantId),
  });

  return (
    <section className="page">
      <header className="page-header">
        <div>
          <p className="eyebrow">Operations</p>
          <h2>Notification Jobs</h2>
        </div>
        <Link className="primary-button" to="/jobs/new">
          Create job
        </Link>
      </header>

      <div className="summary-grid">
        <div className="summary-card">
          <span>Total jobs</span>
          <strong>{jobsQuery.data?.totalElements ?? 0}</strong>
        </div>
        <div className="summary-card">
          <span>Tenant</span>
          <strong>{auth.tenants.find((tenant) => tenant.id === auth.selectedTenantId)?.name ?? '-'}</strong>
        </div>
      </div>

      <div className="table-card">
        <table>
          <thead>
            <tr>
              <th>Campaign</th>
              <th>Status</th>
              <th>Channels</th>
              <th>Scheduled</th>
              <th>Created</th>
              <th>Sent</th>
              <th>Failed</th>
              <th>Retry</th>
            </tr>
          </thead>
          <tbody>
            {jobsQuery.data?.content?.map((job) => (
              <tr key={job.id}>
                <td>
                  <Link to={`/jobs/${job.id}`} className="table-link">
                    <strong>{job.campaignName}</strong>
                    <span className="muted block">{job.title}</span>
                  </Link>
                </td>
                <td>
                  <StatusBadge value={job.status} />
                </td>
                <td>{job.channels.join(', ')}</td>
                <td>{new Date(job.scheduledAt).toLocaleString()}</td>
                <td>{new Date(job.createdAt).toLocaleString()}</td>
                <td>{job.sentCount}</td>
                <td>{job.failedCount}</td>
                <td>{job.retryCount}</td>
              </tr>
            ))}
            {!jobsQuery.data?.content?.length ? (
              <tr>
                <td colSpan="8" className="empty-state-cell">
                  No jobs yet for this tenant.
                </td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>

      <div className="pagination-row">
        <button
          type="button"
          className="secondary-button"
          disabled={page === 0}
          onClick={() => setSearchParams({ page: String(Math.max(page - 1, 0)) })}
        >
          Previous
        </button>
        <span className="muted">
          Page {page + 1} of {jobsQuery.data?.totalPages || 1}
        </span>
        <button
          type="button"
          className="secondary-button"
          disabled={jobsQuery.data ? page + 1 >= jobsQuery.data.totalPages : true}
          onClick={() => setSearchParams({ page: String(page + 1) })}
        >
          Next
        </button>
      </div>
    </section>
  );
}
