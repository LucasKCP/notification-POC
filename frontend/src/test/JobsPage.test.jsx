import { screen, waitFor } from '@testing-library/react';
import JobsPage from '../pages/JobsPage';
import { renderWithProviders } from './test-utils';

describe('JobsPage', () => {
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
          content: [
            {
              id: 11,
              campaignName: 'Daily reminder',
              title: 'Daily Reminder',
              status: 'DELIVERING',
              channels: ['PUSH', 'EMAIL'],
              scheduledAt: '2026-04-08T10:00:00Z',
              createdAt: '2026-04-08T09:00:00Z',
              totalCount: 100,
              sentCount: 80,
              failedCount: 5,
              retryCount: 15,
            },
          ],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
        }),
      });
  });

  it('renders jobs for the selected tenant', async () => {
    renderWithProviders(<JobsPage />, { route: '/jobs' });

    await waitFor(() => {
      expect(screen.getByText('Daily reminder')).toBeInTheDocument();
    });

    expect(screen.getByText('DELIVERING')).toBeInTheDocument();
    expect(screen.getByText('80')).toBeInTheDocument();
  });
});
