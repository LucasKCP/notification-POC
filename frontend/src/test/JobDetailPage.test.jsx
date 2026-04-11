import { Route, Routes } from 'react-router-dom';
import { screen, waitFor } from '@testing-library/react';
import JobDetailPage from '../pages/JobDetailPage';
import { renderWithProviders } from './test-utils';

describe('JobDetailPage', () => {
  beforeEach(() => {
    window.localStorage.setItem(
      'notification-pipeline-auth',
      JSON.stringify({
        token: 'token',
        adminUserId: 1,
        username: 'admin',
        tenants: [{ id: 1, code: 'bank-app', name: 'Bank App' }],
        selectedTenantId: 1,
      })
    );

    global.fetch = vi
      .fn()
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          id: 11,
          campaignName: 'Daily reminder',
          title: 'Daily Reminder',
          body: 'Hello there',
          audienceType: 'ALL_ACTIVE',
          status: 'PARTIALLY_FAILED',
          scheduledAt: '2026-04-08T10:00:00Z',
          createdAt: '2026-04-08T09:00:00Z',
          updatedAt: '2026-04-08T09:05:00Z',
          requestedBy: 'admin',
          channels: ['PUSH', 'EMAIL'],
          totalCount: 3,
          pendingCount: 0,
          processingCount: 0,
          sentCount: 2,
          failedCount: 1,
          retryCount: 0,
          channelSummaries: [
            { channel: 'PUSH', totalCount: 1, sentCount: 1, failedCount: 0, retryCount: 0 },
          ],
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          content: [
            {
              id: 1,
              userId: 'user-001',
              channel: 'PUSH',
              status: 'SENT',
              destination: 'push-user-001',
              retryCount: 0,
              lastErrorMessage: null,
            },
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
        }),
      });
  });

  it('renders job metadata and delivery tasks', async () => {
    renderWithProviders(
      <Routes>
        <Route path="/jobs/:jobId" element={<JobDetailPage />} />
      </Routes>,
      { route: '/jobs/11' }
    );

    await waitFor(() => {
      expect(screen.getByText('Daily reminder')).toBeInTheDocument();
    });

    expect(screen.getByText('PARTIALLY_FAILED')).toBeInTheDocument();
    expect(screen.getByText('user-001')).toBeInTheDocument();
  });
});
