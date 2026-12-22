import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  adminApi,
  type AdminLiveMapResponseDto,
  type AdminOpenRequestSummaryDto,
  type AdminRequestDetailDto,
} from '../api/client';
import { LiveOperationsMapPage } from './live-map/LiveOperationsMapPage';

vi.mock('leaflet', () => {
  const layerGroupMock = {
    addTo: vi.fn().mockReturnThis(),
    clearLayers: vi.fn(),
  };
  const mapMock = {
    remove: vi.fn(),
  };
  const circleMarkerMock = {
    bindPopup: vi.fn().mockReturnThis(),
    on: vi.fn().mockReturnThis(),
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

const SAMPLE_LIVE_MAP: AdminLiveMapResponseDto = {
  generatedAt: '2026-12-22T12:00:00Z',
  staleThresholdSeconds: 45,
  onlineCount: 3,
  liveCount: 1,
  degradedCount: 1,
  staleCount: 1,
  openRequestsCount: 1,
  noTechnicianAlertsCount: 1,
  technicians: [
    {
      technicianId: 'tech-live-1',
      displayName: 'Aarav Sharma',
      online: true,
      presenceStatus: 'AVAILABLE',
      locationState: 'LIVE',
      locationMode: 'WAITING',
      stale: false,
      latitude: 19.133,
      longitude: 72.8295,
      accuracyMeters: 12,
      lastUpdatedAt: '2026-12-22T11:59:50Z',
    },
    {
      technicianId: 'tech-deg-2',
      displayName: 'Priya Nair',
      online: true,
      presenceStatus: 'BUSY',
      locationState: 'DEGRADED',
      locationMode: 'EN_ROUTE',
      stale: false,
      latitude: 19.134,
      longitude: 72.83,
      accuracyMeters: 140,
      lastUpdatedAt: '2026-12-22T11:59:40Z',
    },
    {
      technicianId: 'tech-stale-3',
      displayName: 'Rohan Patil',
      online: true,
      presenceStatus: 'LOCATION_STALE',
      locationState: 'STALE',
      locationMode: 'WAITING',
      stale: true,
      latitude: 19.136,
      longitude: 72.831,
      accuracyMeters: 20,
      lastUpdatedAt: '2026-12-22T11:55:00Z',
    },
  ],
  openRequests: [
    {
      requestId: 'req-alert-1',
      bookingCode: 'QF-2026-500101',
      serviceName: 'Fan repair and installation',
      status: 'NO_TECHNICIAN',
      currentWave: 3,
      reassignmentCount: 0,
      localitySummary: 'Azad Nagar, Andheri West (400053)',
      latitude: 19.1332,
      longitude: 72.8297,
      visitFeePaise: 19900,
      createdAt: '2026-12-22T11:50:00Z',
      noTechnicianAt: '2026-12-22T11:52:00Z',
    },
  ],
};

const SAMPLE_ALERTS: AdminOpenRequestSummaryDto[] = [
  {
    requestId: 'req-alert-1',
    bookingCode: 'QF-2026-500101',
    status: 'NO_TECHNICIAN',
    serviceName: 'Fan repair and installation',
    localitySummary: 'Azad Nagar, Andheri West (400053)',
    currentWave: 3,
    reassignmentCount: 0,
    visitFeePaise: 19900,
    createdAt: '2026-12-22T11:50:00Z',
    noTechnicianAt: '2026-12-22T11:52:00Z',
  },
];

const SAMPLE_DETAIL: AdminRequestDetailDto = {
  requestId: 'req-alert-1',
  bookingCode: 'QF-2026-500101',
  status: 'NO_TECHNICIAN',
  serviceName: 'Fan repair and installation',
  issueDescription: 'Ceiling fan not running',
  localitySummary: 'Azad Nagar, Andheri West (400053)',
  fullAddressLine: 'Flat 402, Azad Nagar, Andheri West, Mumbai 400053',
  visitFeePaise: 19900,
  visitFeeIsPlaceholder: true,
  currentWave: 3,
  reassignmentCount: 0,
  createdAt: '2026-12-22T11:50:00Z',
  rounds: [],
  offers: [
    {
      offerId: 'offer-1',
      dispatchRoundId: 'round-1',
      technicianId: 'tech-stale-3',
      technicianName: 'Rohan Patil',
      waveNumber: 1,
      rankPosition: 1,
      distanceMeters: 240,
      usedLiveGps: true,
      status: 'EXPIRED',
      offeredAt: '2026-12-22T11:50:05Z',
      expiresAt: '2026-12-22T11:50:20Z',
    },
  ],
};

describe('Phase 5 Admin Live Operations Map', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renders LIVE, DEGRADED, STALE (NOT LIVE) badges, NO_TECHNICIAN alerts, offer history, and audited manual assign', async () => {
    vi.spyOn(adminApi, 'getLiveMap').mockResolvedValue(SAMPLE_LIVE_MAP);
    vi.spyOn(adminApi, 'listNoTechnicianAlerts').mockResolvedValue(SAMPLE_ALERTS);
    vi.spyOn(adminApi, 'getDispatchRequestDetail').mockResolvedValue(SAMPLE_DETAIL);
    const assignSpy = vi.spyOn(adminApi, 'manualAssignTechnician').mockResolvedValue({
      ...SAMPLE_DETAIL,
      status: 'ASSIGNED',
      assignedTechnicianId: 'tech-live-1',
      assignedTechnicianName: 'Aarav Sharma',
    });

    const user = userEvent.setup();
    render(<LiveOperationsMapPage />);

    expect(await screen.findByText('Aarav Sharma')).toBeInTheDocument();
    expect(screen.getByText('LIVE')).toBeInTheDocument();
    expect(screen.getByText('DEGRADED')).toBeInTheDocument();
    expect(screen.getAllByText('STALE (NOT LIVE)').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Live Stream Connected')).toBeInTheDocument();

    // Open request detail from NO_TECHNICIAN alert queue
    await user.click(screen.getByRole('button', { name: /Inspect & Assign/i }));
    expect(await screen.findByText(/Flat 402, Azad Nagar/i)).toBeInTheDocument();
    expect(screen.getByText('EXPIRED')).toBeInTheDocument();

    // Validation rejects missing mandatory reason
    await user.selectOptions(screen.getByLabelText(/Assign Technician/i), 'tech-live-1');
    await user.click(screen.getByRole('button', { name: /Confirm Manual Assignment/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/mandatory reason/i);
    expect(assignSpy).not.toHaveBeenCalled();

    // Submit with mandatory reason
    await user.type(
      screen.getByLabelText(/Mandatory Assignment Reason/i),
      'Ops manual dispatch after wave exhaustion'
    );
    await user.click(screen.getByRole('button', { name: /Confirm Manual Assignment/i }));

    await waitFor(() =>
      expect(assignSpy).toHaveBeenCalledWith('req-alert-1', {
        technicianId: 'tech-live-1',
        reason: 'Ops manual dispatch after wave exhaustion',
      })
    );
    expect(await screen.findByText(/Manually assigned Aarav Sharma/i)).toBeInTheDocument();
  });

  it('switches to Hindi/Marathi with NEEDS_REVIEW badge and shows error state when API fails', async () => {
    vi.spyOn(adminApi, 'getLiveMap').mockRejectedValue(new Error('Network down'));
    vi.spyOn(adminApi, 'listNoTechnicianAlerts').mockResolvedValue([]);

    const user = userEvent.setup();
    render(<LiveOperationsMapPage />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      /Unable to load live operations map/i
    );

    await user.selectOptions(screen.getByLabelText(/Display language/i), 'hi');
    expect(screen.getByText(/NEEDS_REVIEW — हिंदी/i)).toBeInTheDocument();
  });
});
