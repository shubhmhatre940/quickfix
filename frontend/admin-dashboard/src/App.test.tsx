import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App';
import { resetCsrfCache } from './api/client';

describe('Admin Dashboard foundation shell', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    resetCsrfCache();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    fetchMock.mockReset();
  });

  it('redirects unauthenticated visitors to the MFA login page', async () => {
    fetchMock.mockImplementation((input: string) => {
      if (input.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              testModeBannerEnabled: true,
              platformTimezone: 'Asia/Kolkata',
              supportedLanguages: ['en', 'hi', 'mr'],
              notice: 'TEST MODE / PLACEHOLDER',
            }),
            { status: 200 }
          )
        );
      }
      if (input.endsWith('/admin/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'tok-1' }),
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
      await screen.findByRole('heading', { name: /quickfix admin sign in/i })
    ).toBeInTheDocument();
    expect(screen.getByText(/test mode/i)).toBeInTheDocument();
  });

  it('signs in with email, password, and TOTP MFA and renders the backend-verified dashboard', async () => {
    const user = userEvent.setup();
    let loggedIn = false;

    fetchMock.mockImplementation((input: string, init?: RequestInit) => {
      if (input.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
            status: 200,
          })
        );
      }
      if (input.endsWith('/admin/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              headerName: 'X-XSRF-TOKEN',
              parameterName: '_csrf',
              token: 'csrf-abc',
            }),
            {
              status: 200,
            }
          )
        );
      }
      if (input.endsWith('/admin/auth/login') && init?.method === 'POST') {
        loggedIn = true;
        return Promise.resolve(
          new Response(
            JSON.stringify({
              id: '00000000-0000-0000-0000-000000000001',
              displayName: 'Pilot Super Admin',
              role: 'SUPER_ADMIN',
              mfaEnabled: true,
              lastLoginAt: '2026-12-08T10:00:00Z',
            }),
            { status: 200 }
          )
        );
      }
      if (input.endsWith('/admin/overview') && loggedIn) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              phase: 'PHASE_1_FOUNDATION',
              actorRole: 'SUPER_ADMIN',
              activeAdminCount: 2,
              activeTechnicianCount: 5,
              recentAuditEventCount: 3,
              generatedAt: '2026-12-08T10:00:00Z',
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

    await user.type(await screen.findByLabelText(/work email/i), 'admin@quickfix.test');
    await user.type(screen.getByLabelText(/password/i), 'StrongPassword!1');
    await user.type(screen.getByLabelText(/authenticator code/i), '123456');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /quickfix admin dashboard/i })
      ).toBeInTheDocument();
    });
    expect(screen.getByText('Pilot Super Admin')).toBeInTheDocument();
    expect(screen.getByText('SUPER_ADMIN')).toBeInTheDocument();
  });
});
