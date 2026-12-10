import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { resetTechnicianCsrfCache } from '../api/client';

const AUTH_PRINCIPAL = {
  id: '00000000-0000-0000-0000-000000000010',
  displayName: 'Ramesh Electrician',
  role: 'TECHNICIAN',
  accountStatus: 'ACTIVE',
  lastLoginAt: '2026-12-10T09:00:00Z',
};

const APPROVED_PROFILE = {
  userId: AUTH_PRINCIPAL.id,
  phoneE164: '+919800000101',
  displayName: 'Ramesh Electrician',
  accountStatus: 'ACTIVE',
  verificationStatus: 'APPROVED',
  activeStatus: true,
  experienceYears: 5,
  bio: 'Azad Nagar specialist',
  preferredLanguage: 'en',
  spokenLanguages: 'en,hi,mr',
  emergencyContactName: 'Suresh',
  emergencyContactPhone: '+919800000199',
  agreementVersion: 'v1.0-PLACEHOLDER-TEST-MODE',
  agreementAcceptedAt: '2026-12-10T08:00:00Z',
  requiredAgreementVersion: 'v1.0-PLACEHOLDER-TEST-MODE',
  agreementIsPlaceholder: true,
  profileCompletionPercent: 100,
  eligibility: {
    technicianId: AUTH_PRINCIPAL.id,
    verificationStatus: 'APPROVED',
    activeStatus: true,
    termsAccepted: true,
    acceptedAgreementVersion: 'v1.0-PLACEHOLDER-TEST-MODE',
    requiredAgreementVersion: 'v1.0-PLACEHOLDER-TEST-MODE',
    profileComplete: true,
    canGoOnline: true,
    blockingReasons: [],
  },
  skills: [
    {
      id: 'skill-1',
      serviceId: '30000000-0000-4000-8000-000000000001',
      serviceName: 'Fan repair and installation',
      skillLevel: 'SENIOR',
      verified: true,
    },
  ],
  serviceAreas: [
    {
      id: 'area-1',
      serviceAreaId: '10000000-0000-4000-8000-000000000001',
      areaName: 'Azad Nagar, Andheri West',
      active: true,
      priority: 1,
    },
  ],
  documents: [],
  termsHistory: [],
};

const OFFLINE_PRESENCE = {
  technicianId: AUTH_PRINCIPAL.id,
  online: false,
  status: 'OFFLINE',
  locationState: 'STOPPED',
  locationSharingEnabled: false,
  locationMode: 'WAITING',
  waitingIntervalSeconds: 30,
  enRouteIntervalSeconds: 10,
  staleThresholdSeconds: 45,
  degradedAccuracyMeters: 100,
  onlineSessionDurationMinutes: 120,
};

const ONLINE_PRESENCE = {
  ...OFFLINE_PRESENCE,
  online: true,
  status: 'AVAILABLE',
  locationState: 'LIVE',
  locationSharingEnabled: true,
  onlineSince: '2026-12-10T09:05:00Z',
  onlineUntil: '2026-12-10T11:05:00Z',
  latestAccuracyM: 14,
  latestLocationAt: '2026-12-10T09:05:00Z',
  lastSeenAt: '2026-12-10T09:05:00Z',
};

function makePosition(lat: number, lng: number, accuracy: number): GeolocationPosition {
  return {
    coords: {
      latitude: lat,
      longitude: lng,
      accuracy,
      altitude: null,
      altitudeAccuracy: null,
      heading: null,
      speed: null,
      toJSON: () => ({}),
    },
    timestamp: Date.now(),
    toJSON: () => ({}),
  };
}

describe('Phase 3 Technician Portal — Geolocation, Presence, i18n, and Profile', () => {
  const fetchMock = vi.fn();
  let successCb: PositionCallback | null = null;
  let errorCb: PositionErrorCallback | null = null;
  const watchPositionMock = vi.fn();
  const clearWatchMock = vi.fn();

  beforeEach(() => {
    resetTechnicianCsrfCache();
    localStorage.clear();
    successCb = null;
    errorCb = null;

    watchPositionMock.mockReset().mockImplementation((onSuccess, onError) => {
      successCb = onSuccess;
      errorCb = onError ?? null;
      return 42;
    });
    clearWatchMock.mockReset();

    Object.defineProperty(navigator, 'geolocation', {
      configurable: true,
      value: {
        watchPosition: watchPositionMock,
        clearWatch: clearWatchMock,
        getCurrentPosition: vi.fn(),
      },
    });
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    fetchMock.mockReset();
  });

  function setupDefaultAuthenticatedMocks(options?: { failLocationNetwork?: boolean }) {
    let locationCalls = 0;
    fetchMock.mockImplementation((input: string, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/public/runtime-status')) {
        return Promise.resolve(
          new Response(JSON.stringify({ testModeBannerEnabled: true, notice: 'TEST MODE' }), {
            status: 200,
          })
        );
      }
      if (url.endsWith('/technician/auth/csrf')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({ headerName: 'X-XSRF-TOKEN', parameterName: '_csrf', token: 'csrf-1' }),
            { status: 200 }
          )
        );
      }
      if (url.endsWith('/technician/me')) {
        return Promise.resolve(new Response(JSON.stringify(AUTH_PRINCIPAL), { status: 200 }));
      }
      if (url.endsWith('/technician/me/profile') && (!init?.method || init.method === 'GET')) {
        return Promise.resolve(new Response(JSON.stringify(APPROVED_PROFILE), { status: 200 }));
      }
      if (url.endsWith('/technician/me/presence')) {
        return Promise.resolve(new Response(JSON.stringify(OFFLINE_PRESENCE), { status: 200 }));
      }
      if (url.endsWith('/technician/me/online') && init?.method === 'POST') {
        return Promise.resolve(new Response(JSON.stringify(ONLINE_PRESENCE), { status: 200 }));
      }
      if (url.endsWith('/technician/me/offline') && init?.method === 'POST') {
        return Promise.resolve(new Response(JSON.stringify(OFFLINE_PRESENCE), { status: 200 }));
      }
      if (url.endsWith('/technician/me/location') && init?.method === 'POST') {
        locationCalls += 1;
        if (options?.failLocationNetwork && locationCalls === 1) {
          return Promise.reject(new TypeError('Failed to fetch'));
        }
        return Promise.resolve(
          new Response(
            JSON.stringify({
              accepted: true,
              snapshotStored: true,
              throttled: false,
              locationState: 'LIVE',
              presenceStatus: 'AVAILABLE',
              recordedAt: new Date().toISOString(),
              serverReceivedAt: new Date().toISOString(),
              accuracyM: 12,
            }),
            { status: 200 }
          )
        );
      }
      if (url.endsWith('/technician/me/location/status') && init?.method === 'POST') {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              ...ONLINE_PRESENCE,
              locationState: 'PERMISSION_DENIED',
            }),
            { status: 200 }
          )
        );
      }
      if (url.endsWith('/technician/catalog/options')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              services: [
                {
                  serviceId: '30000000-0000-4000-8000-000000000001',
                  slug: 'elec-fan',
                  nameEn: 'Fan repair and installation',
                },
              ],
              areas: [
                {
                  areaId: '10000000-0000-4000-8000-000000000001',
                  code: 'AZAD_NAGAR_400053',
                  name: 'Azad Nagar, Andheri West',
                  pincode: '400053',
                },
              ],
            }),
            { status: 200 }
          )
        );
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });
  }

  it('requests geolocation only after explicit consent click, shows persistent banner, and clears watch immediately on GO OFFLINE', async () => {
    const user = userEvent.setup();
    setupDefaultAuthenticatedMocks();

    render(
      <MemoryRouter initialEntries={['/']}>
        <App />
      </MemoryRouter>
    );

    expect(
      await screen.findByRole('heading', { name: /availability & live location/i })
    ).toBeInTheDocument();
    // Must NEVER request geolocation before technician clicks GO ONLINE
    expect(watchPositionMock).not.toHaveBeenCalled();
    expect(localStorage.length).toBe(0);

    await user.click(screen.getByRole('button', { name: /^go online$/i }));
    expect(screen.getByText(/before you go online/i)).toBeInTheDocument();
    expect(watchPositionMock).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: /allow location & go online/i }));
    expect(watchPositionMock).toHaveBeenCalledTimes(1);

    // Simulate GPS fix arriving from browser
    act(() => {
      successCb?.(makePosition(19.1297, 72.833, 14));
    });

    const banner = await screen.findByTestId('location-banner');
    expect(banner).toHaveTextContent(/location sharing on/i);
    expect(banner).toHaveTextContent(/14 m/i);
    expect(screen.getByTestId('dashboard-location-state')).toHaveTextContent('LIVE');

    // GO OFFLINE must clear watch immediately
    await user.click(screen.getAllByRole('button', { name: /^go offline$/i })[0]!);
    await waitFor(() => {
      expect(clearWatchMock).toHaveBeenCalledWith(42);
    });
    expect(screen.queryByTestId('location-banner')).not.toBeInTheDocument();
    expect(localStorage.length).toBe(0);
  });

  it('shows clear error on geolocation permission denied and stops watch without claiming LIVE', async () => {
    const user = userEvent.setup();
    setupDefaultAuthenticatedMocks();

    render(
      <MemoryRouter initialEntries={['/location']}>
        <App />
      </MemoryRouter>
    );

    await user.click(await screen.findByRole('button', { name: /allow location & go online/i }));
    expect(watchPositionMock).toHaveBeenCalledTimes(1);

    act(() => {
      errorCb?.({
        code: 1,
        message: 'User denied Geolocation',
        PERMISSION_DENIED: 1,
        POSITION_UNAVAILABLE: 2,
        TIMEOUT: 3,
      });
    });

    expect(await screen.findByText(/location permission was denied/i)).toBeInTheDocument();
    expect(clearWatchMock).toHaveBeenCalledWith(42);
    expect(screen.getByTestId('telemetry-location-state')).not.toHaveTextContent(/^LIVE$/);
  });

  it('never claims LIVE when network fails during location upload and switches EN/HI/MR without using localStorage', async () => {
    const user = userEvent.setup();
    setupDefaultAuthenticatedMocks({ failLocationNetwork: true });

    render(
      <MemoryRouter initialEntries={['/location']}>
        <App />
      </MemoryRouter>
    );

    // Switch language to Hindi and Marathi
    await user.click(await screen.findByRole('button', { name: 'हिंदी' }));
    expect(screen.getByRole('heading', { name: /लाइव लोकेशन शेयरिंग/i })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'मराठी' }));
    expect(screen.getByRole('heading', { name: /लाइव्ह लोकेशन शेअरिंग/i })).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'EN' }));
    expect(localStorage.length).toBe(0);

    // Go online with initial fix
    await user.click(screen.getByRole('button', { name: /allow location & go online/i }));
    act(() => {
      successCb?.(makePosition(19.1297, 72.833, 14));
    });
    await waitFor(() => {
      expect(screen.getByTestId('telemetry-location-state')).toHaveTextContent('LIVE');
    });

    // Advance Date.now past 30s waiting interval and simulate second fix while network fails
    const originalNow = Date.now;
    Date.now = () => originalNow() + 35_000;
    try {
      act(() => {
        successCb?.(makePosition(19.131, 72.833, 15));
      });
      await waitFor(() => {
        expect(screen.getByTestId('telemetry-location-state')).toHaveTextContent(
          /reconnecting \(not live\)/i
        );
      });
      expect(screen.getByTestId('location-banner')).toHaveTextContent(/not live/i);
    } finally {
      Date.now = originalNow;
    }
  });

  it('renders profile skills, placeholder terms badge, and uploads synthetic test document', async () => {
    const user = userEvent.setup();
    setupDefaultAuthenticatedMocks();

    render(
      <MemoryRouter initialEntries={['/profile']}>
        <App />
      </MemoryRouter>
    );

    expect(
      await screen.findByRole('heading', { name: /profile, skills & verification/i })
    ).toBeInTheDocument();
    expect(screen.getByText(/placeholder — not legal advice/i)).toBeInTheDocument();
    expect(screen.getByText(/synthetic test jpeg, png, webp, or pdf/i)).toBeInTheDocument();

    const fileInput = screen.getByLabelText(/select file/i);
    const syntheticPng = new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'test-id.png', {
      type: 'image/png',
    });
    await user.upload(fileInput, syntheticPng);
    await user.click(screen.getByRole('button', { name: /upload document/i }));

    expect(await screen.findByText(/document uploaded to private storage/i)).toBeInTheDocument();
  });
});
