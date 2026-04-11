import { NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useSession } from '../hooks/useSession';

export default function AppShell() {
  const auth = useAuth();
  useSession();

  return (
    <div className="shell">
      <aside className="shell-sidebar">
        <div>
          <p className="eyebrow">Notification Pipeline</p>
          <h1 className="shell-title">Admin Console</h1>
          <p className="shell-subtitle">
            Create campaigns, watch delivery states, and inspect retry behavior across channels.
          </p>
        </div>

        <div className="shell-nav">
          <NavLink to="/jobs" className="shell-link">
            Jobs
          </NavLink>
          <NavLink to="/jobs/new" className="shell-link">
            New Campaign
          </NavLink>
        </div>

        <div className="shell-footer">
          <label className="field-label" htmlFor="tenant-picker">
            Tenant
          </label>
          <select
            id="tenant-picker"
            className="input"
            value={auth.selectedTenantId ?? ''}
            onChange={(event) => auth.selectTenant(event.target.value)}
          >
            {auth.tenants.map((tenant) => (
              <option key={tenant.id} value={tenant.id}>
                {tenant.name}
              </option>
            ))}
          </select>

          <div className="admin-card">
            <span>{auth.username}</span>
            <button type="button" className="secondary-button" onClick={auth.logout}>
              Logout
            </button>
          </div>
        </div>
      </aside>

      <main className="shell-content">
        <Outlet />
      </main>
    </div>
  );
}
