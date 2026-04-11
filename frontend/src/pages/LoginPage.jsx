import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/api';

export default function LoginPage() {
  const auth = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ username: '', password: '' });

  const loginMutation = useMutation({
    mutationFn: (payload) =>
      apiRequest('/api/auth/login', {
        method: 'POST',
        body: payload,
      }),
    onSuccess: (payload) => {
      auth.login(payload);
      navigate(location.state?.from ?? '/jobs', { replace: true });
    },
  });

  return (
    <div className="login-page">
      <div className="login-card">
        <p className="eyebrow">Spring Boot + React</p>
        <h1>Notification Pipeline</h1>
        <p className="muted">
          Sign in to manage tenant-scoped notification jobs, monitor task fan-out, and inspect retries.
        </p>

        <form
          className="form-stack"
          onSubmit={(event) => {
            event.preventDefault();
            loginMutation.mutate(form);
          }}
        >
          <label className="field-label" htmlFor="username">
            Username
          </label>
          <input
            id="username"
            className="input"
            value={form.username}
            onChange={(event) => setForm((current) => ({ ...current, username: event.target.value }))}
          />

          <label className="field-label" htmlFor="password">
            Password
          </label>
          <input
            id="password"
            className="input"
            type="password"
            value={form.password}
            onChange={(event) => setForm((current) => ({ ...current, password: event.target.value }))}
          />

          {loginMutation.error ? <p className="error-text">{loginMutation.error.message}</p> : null}

          <button className="primary-button" type="submit" disabled={loginMutation.isPending}>
            {loginMutation.isPending ? 'Signing in...' : 'Sign in'}
          </button>
        </form>
      </div>
    </div>
  );
}
