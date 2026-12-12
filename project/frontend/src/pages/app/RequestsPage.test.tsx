import type { PageResponse } from '@/types/api';
import type { EmergencyRequestView } from '@/types/domain';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '@/components/ui';

const mocks = vi.hoisted(() => ({ apiGet: vi.fn(), apiPost: vi.fn() }));

vi.mock('@/lib/auth', () => ({
  useAuth: () => ({
    user: {
      memberships: [{ organizationId: 1, organizationName: 'Demo Hospital', role: 'HOSPITAL_ADMIN' }],
    },
    organizationId: 1,
    hasPermission: () => true,
    hasAnyPermission: () => true,
    hasRole: (role: string) => role === 'PLATFORM_ADMIN',
  }),
}));

vi.mock('@/lib/api', () => ({
  api: {
    get: mocks.apiGet,
    post: mocks.apiPost,
    createIdempotencyKey: vi.fn(() => 'test-key'),
  },
  getErrorMessage: (error: unknown) => String(error),
}));

import { RequestsPage } from './RequestsPage';

const REQUESTS_PER_PAGE = 10;

function createRequest(id: number): EmergencyRequestView {
  return {
    id,
    requestNumber: `REQ-${String(id).padStart(4, '0')}`,
    organizationId: 1,
    organizationName: 'Demo Hospital',
    bloodGroup: 'O_POSITIVE',
    componentType: 'RED_CELLS',
    quantity: 1,
    priority: 'URGENT',
    requiredBy: '2027-01-01T12:00:00Z',
    status: 'PENDING_VERIFICATION',
  };
}

function readLastQuery() {
  const [, options] = mocks.apiGet.mock.calls.at(-1) as [string, { query: Record<string, unknown> }];
  return options.query;
}

function renderRequestsPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <ToastProvider>
        <MemoryRouter><RequestsPage /></MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

describe('RequestsPage server-side listing', () => {
  beforeEach(() => {
    mocks.apiGet.mockReset();
    mocks.apiPost.mockReset();
    mocks.apiGet.mockImplementation(async (_path: string, { query }: { query: Record<string, unknown> }) => {
      const page = Number(query.page ?? 0);
      const content = page === 0
        ? Array.from({ length: REQUESTS_PER_PAGE }, (_, index) => createRequest(index + 1))
        : [createRequest(11)];
      return {
        content,
        page,
        size: REQUESTS_PER_PAGE,
        totalElements: 11,
        totalPages: 2,
      } satisfies PageResponse<EmergencyRequestView>;
    });
  });

  it('requests bounded server pages and keeps search, filters, sorting, and page controls server-side', async () => {
    const user = userEvent.setup();
    renderRequestsPage();

    await waitFor(() => expect(readLastQuery()).toMatchObject({
      page: 0,
      size: REQUESTS_PER_PAGE,
      status: undefined,
      search: undefined,
      priority: undefined,
      sort: 'requiredBy,asc',
    }));
    expect(await screen.findByText(/Page 1 of 2/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Next page' }));
    await waitFor(() => expect(readLastQuery().page).toBe(1));
    expect(await screen.findAllByText('REQ-0011')).toHaveLength(2); // desktop table and mobile card list

    await user.selectOptions(screen.getByLabelText('Request status'), 'APPROVED');
    await waitFor(() => expect(readLastQuery()).toMatchObject({ page: 0, status: 'APPROVED' }));

    const search = screen.getByRole('searchbox', { name: 'Search requests' });
    await user.type(search, 'REQ-1042');
    await waitFor(() => expect(readLastQuery()).toMatchObject({ page: 0, search: 'REQ-1042' }));

    await user.selectOptions(screen.getByLabelText('Request priority'), 'CRITICAL');
    await waitFor(() => expect(readLastQuery()).toMatchObject({ page: 0, priority: 'CRITICAL' }));

    await user.click(screen.getByRole('button', { name: /^Priority$/ }));
    await waitFor(() => expect(readLastQuery()).toMatchObject({ page: 0, sort: 'priority,asc' }));

    await user.click(screen.getByRole('button', { name: 'Next page' }));
    await waitFor(() => expect(readLastQuery().page).toBe(1));
    await user.click(screen.getByRole('button', { name: 'Previous page' }));
    await waitFor(() => expect(readLastQuery().page).toBe(0));
    expect(mocks.apiGet).toHaveBeenLastCalledWith('/emergency-requests', expect.objectContaining({
      query: expect.objectContaining({ page: 0, size: REQUESTS_PER_PAGE, sort: 'priority,asc' }),
    }));
  // This full interaction sequence runs after the shared jsdom worker startup,
  // and takes ~18 seconds on the Windows CI-equivalent host when isolated.
  }, 40_000);
});
