import type { PageResponse } from '@/types/api';
import type { DispatchView } from '@/types/domain';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '@/components/ui';

const mocks = vi.hoisted(() => ({ apiGet: vi.fn(), apiPost: vi.fn() }));

vi.mock('@/lib/auth', () => ({
  useAuth: () => ({
    user: { memberships: [{ organizationId: 1, organizationName: 'Demo Bank', role: 'BLOOD_BANK_ADMIN' }] },
    organizationId: 1,
    hasPermission: () => true,
    hasRole: (role: string) => role === 'PLATFORM_ADMIN',
  }),
}));

vi.mock('@/lib/api', () => ({
  api: { get: mocks.apiGet, post: mocks.apiPost, createIdempotencyKey: vi.fn(() => 'test-key') },
  getErrorMessage: (error: unknown) => String(error),
}));

import { DispatchPage } from './DispatchPage';

const PAGE_SIZE = 20;

function createDispatch(id: number): DispatchView {
  return {
    id,
    publicId: `DSP-${String(id).padStart(4, '0')}`,
    reservationId: id + 100,
    requestId: id + 200,
    organizationId: 1,
    assignedStaff: `Staff ${id}`,
    status: id === 21 ? 'INCIDENT' : 'IN_TRANSIT',
    dispatchedAt: '2027-01-01T12:00:00Z',
  };
}

function readDispatchQuery() {
  const [, options] = mocks.apiGet.mock.calls
    .filter(([path]) => path === '/dispatches')
    .at(-1) as [string, { query: Record<string, unknown> }];
  return options.query;
}

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <ToastProvider><MemoryRouter><DispatchPage /></MemoryRouter></ToastProvider>
    </QueryClientProvider>,
  );
}

describe('DispatchPage server-side listing', () => {
  beforeEach(() => {
    mocks.apiGet.mockReset();
    mocks.apiPost.mockReset();
    mocks.apiGet.mockImplementation(async (path: string, options?: { query?: Record<string, unknown> }) => {
      if (path === '/dispatches') {
        const query = options?.query ?? {};
        const page = Number(query.page ?? 0);
        const content = page === 0
          ? Array.from({ length: PAGE_SIZE }, (_, index) => createDispatch(index + 1))
          : [createDispatch(21)];
        return { content, page, size: PAGE_SIZE, totalElements: 21, totalPages: 2 } satisfies PageResponse<DispatchView>;
      }
      if (path === '/organizations') {
        return { content: [{ id: 1, name: 'Demo Bank' }], page: 0, size: 100, totalElements: 1, totalPages: 1 };
      }
      return { content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 };
    });
  });

  it('uses bounded server paging, filters, search, and supported sort fields', async () => {
    const user = userEvent.setup();
    renderPage();

    await waitFor(() => expect(readDispatchQuery()).toMatchObject({
      page: 0,
      size: PAGE_SIZE,
      sort: 'dispatchedAt,desc',
    }));
    expect(await screen.findByText(/Page 1 of 2/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Next page' }));
    await waitFor(() => expect(readDispatchQuery().page).toBe(1));
    expect(await screen.findAllByText('DSP-0021')).toHaveLength(2);

    await user.selectOptions(screen.getByLabelText('Dispatch status'), 'INCIDENT');
    await waitFor(() => expect(readDispatchQuery()).toMatchObject({ page: 0, status: 'INCIDENT' }));
    fireEvent.change(screen.getByRole('searchbox', { name: 'Search dispatches' }), { target: { value: 'DSP-0042' } });
    await waitFor(() => expect(readDispatchQuery()).toMatchObject({ page: 0, search: 'DSP-0042' }));
    await user.click(screen.getByRole('button', { name: /^Status$/ }));
    await waitFor(() => expect(readDispatchQuery()).toMatchObject({ page: 0, sort: 'status,asc' }));
  }, 20_000);
});
