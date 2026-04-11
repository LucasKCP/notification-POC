import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../lib/api';

const channelOptions = ['PUSH', 'EMAIL', 'SMS'];

function toIsoDate(localValue) {
  return new Date(localValue).toISOString();
}

export default function NewJobPage() {
  const auth = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    campaignName: '',
    title: '',
    body: '',
    scheduledAt: new Date(Date.now() + 60_000).toISOString().slice(0, 16),
    channels: ['PUSH', 'EMAIL'],
  });

  const createMutation = useMutation({
    mutationFn: (payload) =>
      apiRequest('/api/jobs', {
        method: 'POST',
        token: auth.token,
        tenantId: auth.selectedTenantId,
        body: payload,
      }),
    onSuccess: (jobId) => navigate(`/jobs/${jobId}`),
  });

  return (
    <section className="page">
      <header className="page-header">
        <div>
          <p className="eyebrow">Campaign Setup</p>
          <h2>Create notification job</h2>
        </div>
      </header>

      <div className="form-card">
        <form
          className="form-grid"
          onSubmit={(event) => {
            event.preventDefault();
            createMutation.mutate({
              campaignName: form.campaignName,
              title: form.title,
              body: form.body,
              scheduledAt: toIsoDate(form.scheduledAt),
              channels: form.channels,
              audienceFilter: null,
            });
          }}
        >
          <label className="field-label" htmlFor="campaignName">
            Campaign name
          </label>
          <input
            id="campaignName"
            className="input"
            value={form.campaignName}
            onChange={(event) => setForm((current) => ({ ...current, campaignName: event.target.value }))}
          />

          <label className="field-label" htmlFor="title">
            Notification title
          </label>
          <input
            id="title"
            className="input"
            value={form.title}
            onChange={(event) => setForm((current) => ({ ...current, title: event.target.value }))}
          />

          <label className="field-label" htmlFor="body">
            Message body
          </label>
          <textarea
            id="body"
            className="input textarea"
            value={form.body}
            onChange={(event) => setForm((current) => ({ ...current, body: event.target.value }))}
          />

          <label className="field-label" htmlFor="scheduledAt">
            Scheduled time
          </label>
          <input
            id="scheduledAt"
            className="input"
            type="datetime-local"
            value={form.scheduledAt}
            onChange={(event) => setForm((current) => ({ ...current, scheduledAt: event.target.value }))}
          />

          <div>
            <p className="field-label">Audience</p>
            <div className="pill-row">
              <span className="pill active">All active recipients</span>
            </div>
          </div>

          <div>
            <p className="field-label">Channels</p>
            <div className="checkbox-grid">
              {channelOptions.map((channel) => (
                <label key={channel} className="checkbox-option">
                  <input
                    type="checkbox"
                    checked={form.channels.includes(channel)}
                    onChange={(event) =>
                      setForm((current) => ({
                        ...current,
                        channels: event.target.checked
                          ? [...current.channels, channel]
                          : current.channels.filter((value) => value !== channel),
                      }))
                    }
                  />
                  {channel}
                </label>
              ))}
            </div>
          </div>

          {createMutation.error ? <p className="error-text">{createMutation.error.message}</p> : null}

          <div className="actions-row">
            <button className="primary-button" type="submit" disabled={createMutation.isPending}>
              {createMutation.isPending ? 'Creating...' : 'Create job'}
            </button>
          </div>
        </form>
      </div>
    </section>
  );
}
