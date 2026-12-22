import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { technicianApi, type TechnicianJobDto, type TechnicianOfferDto } from '../api/client';
import { I18nProvider } from '../i18n/I18nContext';
import { LocationTrackerContext } from './location/useLocationTracker';
import { OffersAndJobsPage } from './offers/OffersAndJobsPage';

const FUTURE_EXPIRY = new Date(Date.now() + 14_000).toISOString();

const SAMPLE_OFFER: TechnicianOfferDto = {
  offerId: 'offer-101',
  serviceRequestId: 'req-101',
  bookingCode: 'QF-2026-501111',
  serviceName: 'Fan repair and installation',
  issueDescription: 'Ceiling fan not running',
  localitySummary: 'Azad Nagar, Andheri West (400053)',
  visitFeePaise: 19900,
  visitFeeIsPlaceholder: true,
  waveNumber: 1,
  distanceMeters: 350,
  usedLiveGps: true,
  status: 'PENDING',
  offeredAt: new Date().toISOString(),
  expiresAt: FUTURE_EXPIRY,
  remainingSeconds: 14,
};

const SAMPLE_JOB: TechnicianJobDto = {
  requestId: 'req-101',
  bookingCode: 'QF-2026-501111',
  status: 'ASSIGNED',
  serviceName: 'Fan repair and installation',
  issueDescription: 'Ceiling fan not running',
  localitySummary: 'Azad Nagar, Andheri West (400053)',
  fullAddressLine: 'Flat 402, Sea View Tower, Azad Nagar, Andheri West',
  landmark: 'Near Azad Nagar Metro',
  pincode: '400053',
  destinationLatitude: 19.133,
  destinationLongitude: 72.8295,
  googleMapsNavigationUrl: 'https://www.google.com/maps/dir/?api=1&destination=19.133,72.8295',
  customerDisplayName: 'Priya Sharma',
  customerPhoneE164: '+919800012345',
  visitFeePaise: 19900,
  visitFeeIsPlaceholder: true,
};

function renderWithProviders() {
  const refreshState = vi.fn().mockResolvedValue(undefined);
  render(
    <I18nProvider>
      <LocationTrackerContext.Provider
        value={{
          profile: null,
          presence: null,
          loading: false,
          actionBusy: false,
          watchActive: true,
          networkLost: false,
          pendingRetryCount: 0,
          lastThrottled: false,
          locationError: null,
          poorAccuracyMeters: null,
          refreshState,
          startGoOnline: vi.fn(),
          goOffline: vi.fn().mockResolvedValue(undefined),
          pauseAvailability: vi.fn().mockResolvedValue(undefined),
          resumeAvailability: vi.fn().mockResolvedValue(undefined),
          renewSession: vi.fn().mockResolvedValue(undefined),
          switchLocationMode: vi.fn().mockResolvedValue(undefined),
          clearLocationError: vi.fn(),
        }}
      >
        <OffersAndJobsPage />
      </LocationTrackerContext.Provider>
    </I18nProvider>
  );
  return { refreshState };
}

describe('Phase 5 Technician Offers & Jobs Screen', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('shows offer countdown and locality only before acceptance, then unlocks full address, Google Maps link, EN_ROUTE, and ARRIVED', async () => {
    const listOffersSpy = vi
      .spyOn(technicianApi, 'listMyOffers')
      .mockResolvedValueOnce([SAMPLE_OFFER])
      .mockResolvedValue([]);
    const listJobsSpy = vi
      .spyOn(technicianApi, 'listMyJobs')
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([SAMPLE_JOB])
      .mockResolvedValueOnce([{ ...SAMPLE_JOB, status: 'EN_ROUTE' }])
      .mockResolvedValue([{ ...SAMPLE_JOB, status: 'ARRIVED' }]);

    const acceptSpy = vi.spyOn(technicianApi, 'acceptOffer').mockResolvedValue(SAMPLE_JOB);
    const statusSpy = vi
      .spyOn(technicianApi, 'updateJobStatus')
      .mockResolvedValueOnce({ ...SAMPLE_JOB, status: 'EN_ROUTE' })
      .mockResolvedValueOnce({ ...SAMPLE_JOB, status: 'ARRIVED' });

    const user = userEvent.setup();
    const { refreshState } = renderWithProviders();

    expect(await screen.findByText(/Fan repair and installation/i)).toBeInTheDocument();
    expect(screen.getByText(/Azad Nagar, Andheri West/i)).toBeInTheDocument();
    expect(screen.getByText(/s left/i)).toBeInTheDocument();
    expect(screen.queryByText(/Flat 402, Sea View Tower/i)).not.toBeInTheDocument();

    // Accept offer -> unlocks full address + Google Maps link + refreshes location mode
    await user.click(screen.getByRole('button', { name: /Accept Offer/i }));
    await waitFor(() => expect(acceptSpy).toHaveBeenCalledWith('offer-101'));
    expect(refreshState).toHaveBeenCalled();

    expect(await screen.findByText(/Flat 402, Sea View Tower/i)).toBeInTheDocument();
    const mapsLink = screen.getByRole('link', { name: /Navigate with Google Maps/i });
    expect(mapsLink).toHaveAttribute(
      'href',
      'https://www.google.com/maps/dir/?api=1&destination=19.133,72.8295'
    );

    // Transition ASSIGNED -> EN_ROUTE -> ARRIVED
    await user.click(screen.getByRole('button', { name: /Start Travel \(EN_ROUTE\)/i }));
    await waitFor(() => expect(statusSpy).toHaveBeenCalledWith('req-101', { status: 'EN_ROUTE' }));

    const arrivedBtn = await screen.findByRole('button', { name: /Mark Arrived \(ARRIVED\)/i });
    await user.click(arrivedBtn);
    await waitFor(() => expect(statusSpy).toHaveBeenCalledWith('req-101', { status: 'ARRIVED' }));

    expect(listOffersSpy).toHaveBeenCalled();
    expect(listJobsSpy).toHaveBeenCalled();
  });

  it('requires a mandatory reason before cancelling an assigned job', async () => {
    vi.spyOn(technicianApi, 'listMyOffers').mockResolvedValue([]);
    vi.spyOn(technicianApi, 'listMyJobs').mockResolvedValue([SAMPLE_JOB]);
    const cancelSpy = vi.spyOn(technicianApi, 'cancelAssignedJob').mockResolvedValue({
      cancellationsInLast7Days: 3,
      adminReviewOpened: true,
    });

    const user = userEvent.setup();
    renderWithProviders();

    await user.click(await screen.findByRole('button', { name: /Cancel Assigned Job/i }));
    await user.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/at least 3 characters/i);
    expect(cancelSpy).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText(/Cancellation Reason/i), 'Bike puncture on Link Road');
    await user.click(screen.getByRole('button', { name: /Confirm Cancellation/i }));
    await waitFor(() =>
      expect(cancelSpy).toHaveBeenCalledWith('req-101', {
        reason: 'Bike puncture on Link Road',
      })
    );
    expect(await screen.findByText(/admin reliability review opened/i)).toBeInTheDocument();
  });
});
