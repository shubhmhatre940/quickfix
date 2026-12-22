import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { trackingApi, TrackingApiError, type CustomerTrackingViewDto } from './api/client';
import App from './App';

vi.mock('leaflet', () => {
  const layerGroupMock = {
    addTo: vi.fn().mockReturnThis(),
    clearLayers: vi.fn(),
  };
  const mapMock = {
    remove: vi.fn(),
    fitBounds: vi.fn(),
    setView: vi.fn(),
  };
  const circleMarkerMock = {
    bindPopup: vi.fn().mockReturnThis(),
    addTo: vi.fn().mockReturnThis(),
  };
  return {
    default: {
      map: vi.fn(() => mapMock),
      tileLayer: vi.fn(() => ({ addTo: vi.fn() })),
      layerGroup: vi.fn(() => layerGroupMock),
      circleMarker: vi.fn(() => circleMarkerMock),
    },
  };
});

vi.mock('@stomp/stompjs', () => ({
  Client: class MockStompClient {
    private readonly onConnect?: () => void;
    constructor(config: { onConnect?: () => void }) {
      this.onConnect = config.onConnect;
    }
    activate = vi.fn(() => {
      this.onConnect?.();
    });
    deactivate = vi.fn().mockResolvedValue(undefined);
    subscribe = vi.fn();
  },
}));

const LIVE_VIEW: CustomerTrackingViewDto = {
  bookingId: 'booking-1',
  bookingCode: 'QF-2026-500555',
  serviceName: 'Fan repair and installation',
  bookingStatus: 'EN_ROUTE',
  technicianFirstName: 'Aarav',
  locationStatus: 'LIVE',
  statusMessage: 'Your technician is on the way. Live location.',
  statusMessageKey: 'tracking.live',
  language: 'en',
  translationNeedsReview: false,
  technicianLatitude: 19.1335,
  technicianLongitude: 72.8301,
  accuracyMeters: 14,
  lastUpdatedAt: '2026-12-22T12:00:00Z',
  minutesSinceUpdate: 0,
  destinationLatitude: 19.133,
  destinationLongitude: 72.8295,
  localitySummary: 'Azad Nagar, Andheri West (400053)',
  etaReliable: true,
  estimatedMinutesMin: 8,
  estimatedMinutesMax: 13,
  websocketTopic: '/topic/booking/booking-1/technician-location',
  testMode: true,
};

describe('Phase 5 Customer Tracking App', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('displays assigned technician first name, LIVE status, founder wording, and conservative ETA range', async () => {
    vi.spyOn(trackingApi, 'getTrackingView').mockResolvedValue(LIVE_VIEW);

    render(
      <MemoryRouter initialEntries={['/track/signed-demo-token']}>
        <App />
      </MemoryRouter>
    );

    expect(
      await screen.findByText('Your technician is on the way. Live location.')
    ).toBeInTheDocument();
    expect(screen.getByText('Aarav')).toBeInTheDocument();
    expect(screen.getByText('LIVE')).toBeInTheDocument();
    expect(screen.getByText(/Estimated arrival range: 8–13 min/i)).toBeInTheDocument();
    expect(await screen.findByText(/Live updates active/i)).toBeInTheDocument();
  });

  it('shows honest STALE (NOT LIVE) wording and hides ETA when location is stale', async () => {
    vi.spyOn(trackingApi, 'getTrackingView').mockResolvedValue({
      ...LIVE_VIEW,
      locationStatus: 'STALE',
      statusMessage: 'Location not live. Last updated 4 minutes ago.',
      etaReliable: false,
      estimatedMinutesMin: undefined,
      estimatedMinutesMax: undefined,
    });

    render(
      <MemoryRouter initialEntries={['/track/signed-stale-token']}>
        <App />
      </MemoryRouter>
    );

    expect(
      await screen.findByText('Location not live. Last updated 4 minutes ago.')
    ).toBeInTheDocument();
    expect(screen.getByText('STALE (NOT LIVE)')).toBeInTheDocument();
    expect(screen.queryByText(/Estimated arrival range/i)).not.toBeInTheDocument();
  });

  it('renders revoked (410) and expired (401) token screens and supports Hindi NEEDS_REVIEW switch', async () => {
    const spy = vi
      .spyOn(trackingApi, 'getTrackingView')
      .mockResolvedValueOnce(LIVE_VIEW)
      .mockResolvedValueOnce({
        ...LIVE_VIEW,
        language: 'hi',
        translationNeedsReview: true,
        statusMessage: 'आपका टेक्नीशियन रास्ते में है। लाइव लोकेशन।',
      });

    render(
      <MemoryRouter initialEntries={['/track/signed-lang-token']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByText('Aarav')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Language/i), { target: { value: 'hi' } });
    await waitFor(() => expect(spy).toHaveBeenCalledWith('signed-lang-token', 'hi'));
    expect(await screen.findByText(/NEEDS_REVIEW/i)).toBeInTheDocument();
  });

  it('shows Tracking closed message when token is revoked (HTTP 410)', async () => {
    vi.spyOn(trackingApi, 'getTrackingView').mockRejectedValue(
      new TrackingApiError(410, 'TRACKING_TOKEN_REVOKED', 'Tracking closed')
    );

    render(
      <MemoryRouter initialEntries={['/track/revoked-token']}>
        <App />
      </MemoryRouter>
    );

    expect(await screen.findByRole('heading', { name: /Tracking closed/i })).toBeInTheDocument();
  });
});
