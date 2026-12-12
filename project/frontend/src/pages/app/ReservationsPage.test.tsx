import type { PageResponse } from '@/types/api';
import type { ReservationView } from '@/types/domain';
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

import { ReservationsPage } from './ReservationsPage';

const PAGE_SIZE = 20;

function createReservation(id: number): ReservationView {
  return {
    id,
    publicId: `RES-${String(id).padStart(4, '0')}`,
    unitId: id + 100,
    unitNumber: `UNIT-${id}`,
    requestId: 7,
    organizationId: 1,
    status: id === 21 ? 'CONFIRMED' : 'ACTIVE',
    expiresAt: '2027-01-01T12:00:00Z',
  };
}

function readReservationQuery() {
  const [, options] = mocks.apiGet.mock.calls
    .filter(([path]) => path === '/reservations')
    .at(-1) as [string, { query: Record<string, unknown> }];
  return options.query;
}

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <ToastProvider><MemoryRouter><ReservationsPage /></MemoryRouter></ToastProvider>
    </QueryClientProvider>,
  );
}

describe('ReservationsPage server-side listing', () => {
  beforeEach(() => {
    mocks.apiGet.mockReset();
    mocks.apiPost.mockReset();
    mocks.apiGet.mockImplementation(async (path: string, options?: { query?: Record<string, unknown> }) => {
      if (path === '/organizations') {
        return { content: [{ id: 1, name: 'Demo Bank' }], page: 0, size: 100, totalElements: 1, totalPages: 1 };
      }
      if (path === '/reservations') {
        const query = options?.query ?? {};
        const page = Number(query.page ?? 0);
        const content = page === 0
          ? Array.from({ length: PAGE_SIZE }, (_, index) => createReservation(index + 1))
          : [createReservation(21)];
        return { content, page, size: PAGE_SIZE, totalElements: 21, totalPages: 2 } satisfies PageResponse<ReservationView>;
      }
      return { content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 };
    });
  });

  it('uses bounded, filtered, server-sorted pages and next/previous controls', async () => {
    const user = userEvent.setup();
    renderPage();

    await waitFor(() => expect(readReservationQuery()).toMatchObject({
      page: 0,
      size: PAGE_SIZE,
      sort: 'expiresAt,asc',
    }));
    expect(await screen.findByText(/Page 1 of 2/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Next page' }));
    await waitFor(() => expect(readReservationQuery().page).toBe(1));
    expect(await screen.findAllByText('RES-0021')).toHaveLength(2);

    await user.selectOptions(screen.getByLabelText('Reservation status'), 'CONFIRMED');
    await waitFor(() => expect(readReservationQuery()).toMatchObject({ page: 0, status: 'CONFIRMED' }));
    fireEvent.change(screen.getByRole('searchbox', { name: 'Search reservations' }), { target: { value: 'RES-0042' } });
    await waitFor(() => expect(readReservationQuery()).toMatchObject({ page: 0, search: 'RES-0042' }));
    await user.click(screen.getByRole('button', { name: /^Status$/ }));
    await waitFor(() => expect(readReservationQuery()).toMatchObject({ page: 0, sort: 'status,asc' }));
  }, 20_000);
});
