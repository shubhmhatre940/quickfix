import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App';
import { resetTechnicianCsrfCache } from './api/client';

describe('Technician Portal foundation shell', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    resetTechnicianCsrfCache();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    fetchMock.mockReset();
  });

  it('redirects unauthenticated visitors to technician login', async () => {
    fetchMock.mockImplementation((input: string) => {
      if (input.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
            status: 200,
          })
        );
      }
      if (input.endsWith('/technician/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 't-csrf' }),
            {
              status: 200,
            }
          )
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify({ code: 'UNAUTHENTICATED' }), { status: 401 })
      );
    });

    render(
      <MemoryRouter initialEntries={['/']}>
        <App />
      </MemoryRouter>
    );

    expect(
      await screen.findByRole('heading', { name: /quickfix technician portal/i })
    ).toBeInTheDocument();
  });

  it('signs in with registered E.164 phone and password and renders placeholder portal', async () => {
    const user = userEvent.setup();

    fetchMock.mockImplementation((input: string, init?: RequestInit) => {
      if (input.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
            status: 200,
          })
        );
      }
      if (input.endsWith('/technician/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              headerName: 'X-XSRF-TOKEN',
              parameterName: '_csrf',
              token: 't-csrf-2',
            }),
            {
              status: 200,
            }
          )
        );
      }
      if (input.endsWith('/technician/auth/login') && init?.method === 'POST') {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: '00000000-0000-0000-0000-000000000002',
              displayName: 'Test Electrician',
              role: 'TECHNICIAN',
              accountStatus: 'ACTIVE',
              lastLoginAt: '2026-12-08T10:00:00Z',
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(
        new Response(JSON.stringify({ code: 'UNAUTHENTICATED' }), { status: 401 })
      );
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <App />
      </MemoryRouter>
    );

    await user.type(await screen.findByLabelText(/registered phone/i), '+919000000001');
    await user.type(screen.getByLabelText(/password/i), 'TechPassword!1');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: /^technician portal$/i })).toBeInTheDocument();
    });
    expect(screen.getByText(/test electrician/i)).toBeInTheDocument();
  });
});
