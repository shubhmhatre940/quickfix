import { useCallback, useEffect, useState } from 'react';
import {
  technicianApi,
  TechnicianApiError,
  type TechnicianJobDto,
  type TechnicianOfferDto,
} from '../../api/client';
import { useI18n } from '../../i18n/useI18n';
import { useLocationTracker } from '../location/useLocationTracker';

const POLL_INTERVAL_MS = 5000;

function formatRupees(paise?: number): string {
  if (typeof paise !== 'number') return '—';
  return `₹${(paise / 100).toFixed(paise % 100 === 0 ? 0 : 2)}`;
}

function secondsRemaining(expiresAt?: string, nowMs = Date.now()): number {
  if (!expiresAt) return 0;
  const target = new Date(expiresAt).getTime();
  if (Number.isNaN(target)) return 0;
  return Math.max(0, Math.ceil((target - nowMs) / 1000));
}

function isActiveJobStatus(status?: string): boolean {
  return status === 'ASSIGNED' || status === 'EN_ROUTE' || status === 'ARRIVED';
}

export function OffersAndJobsPage() {
  const { t } = useI18n();
  const { refreshState } = useLocationTracker();

  const [offers, setOffers] = useState<TechnicianOfferDto[]>([]);
  const [jobs, setJobs] = useState<TechnicianJobDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [declineReasons, setDeclineReasons] = useState<Record<string, string>>({});
  const [cancelOpenJobId, setCancelOpenJobId] = useState<string | null>(null);
  const [cancelReason, setCancelReason] = useState('');
  const [nowMs, setNowMs] = useState(() => Date.now());

  const loadData = useCallback(async () => {
    setLoadError(null);
    try {
      const [loadedOffers, loadedJobs] = await Promise.all([
        technicianApi.listMyOffers(),
        technicianApi.listMyJobs(),
      ]);
      setOffers(loadedOffers);
      setJobs(loadedJobs);
    } catch (err) {
      setLoadError(
        err instanceof TechnicianApiError ? err.message : 'Unable to load offers and jobs.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
    const poll = window.setInterval(() => {
      void loadData();
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(poll);
  }, [loadData]);

  // Live 1-second countdown timer for pending offers
  useEffect(() => {
    const tick = window.setInterval(() => {
      setNowMs(Date.now());
    }, 1000);
    return () => window.clearInterval(tick);
  }, []);

  const handleAccept = async (offerId: string) => {
    setBusyId(offerId);
    setActionError(null);
    setActionSuccess(null);
    try {
      const acceptedJob = await technicianApi.acceptOffer(offerId);
      setActionSuccess(`${t.offersAcceptedBanner} (${acceptedJob.bookingCode ?? 'Assigned'})`);
      await Promise.all([loadData(), refreshState()]);
    } catch (err) {
      setActionError(err instanceof TechnicianApiError ? err.message : 'Unable to accept offer.');
      await loadData();
    } finally {
      setBusyId(null);
    }
  };

  const handleDecline = async (offerId: string) => {
    setBusyId(offerId);
    setActionError(null);
    setActionSuccess(null);
    try {
      const reason = declineReasons[offerId]?.trim();
      await technicianApi.declineOffer(offerId, reason ? { reason } : undefined);
      setActionSuccess(t.offersDeclinedBanner);
      await loadData();
    } catch (err) {
      setActionError(err instanceof TechnicianApiError ? err.message : 'Unable to decline offer.');
    } finally {
      setBusyId(null);
    }
  };

  const handleStatusUpdate = async (jobId: string, targetStatus: 'EN_ROUTE' | 'ARRIVED') => {
    setBusyId(jobId);
    setActionError(null);
    setActionSuccess(null);
    try {
      await technicianApi.updateJobStatus(jobId, { status: targetStatus });
      setActionSuccess(`${t.jobsStatusUpdatedBanner} (${targetStatus})`);
      await Promise.all([loadData(), refreshState()]);
    } catch (err) {
      setActionError(
        err instanceof TechnicianApiError ? err.message : 'Unable to update job status.'
      );
    } finally {
      setBusyId(null);
    }
  };

  const handleCancelJob = async (jobId: string) => {
    if (cancelReason.trim().length < 3) {
      setActionError(t.jobsCancelReasonError);
      return;
    }
    setBusyId(jobId);
    setActionError(null);
    setActionSuccess(null);
    try {
      const result = await technicianApi.cancelAssignedJob(jobId, {
        reason: cancelReason.trim(),
      });
      setCancelOpenJobId(null);
      setCancelReason('');
      const reviewNote = result.adminReviewOpened
        ? ` (7-day cancellations: ${result.cancellationsInLast7Days ?? 3} — admin reliability review opened)`
        : '';
      setActionSuccess(`${t.jobsCancelledBanner}${reviewNote}`);
      await Promise.all([loadData(), refreshState()]);
    } catch (err) {
      setActionError(
        err instanceof TechnicianApiError ? err.message : 'Unable to cancel assigned job.'
      );
    } finally {
      setBusyId(null);
    }
  };

  return (
    <>
      <section className="qf-card" aria-labelledby="offers-heading">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 8,
            marginBottom: 8,
          }}
        >
          <h2 id="offers-heading" style={{ margin: 0, fontSize: '1.15rem' }}>
            {t.offersPendingSection} ({offers.length})
          </h2>
          <button
            type="button"
            className="qf-button qf-button--secondary"
            onClick={() => void loadData()}
          >
            {t.refreshLabel}
          </button>
        </div>

        <p className="qf-muted" style={{ marginTop: 0 }}>
          {t.offersLocalityOnlyNote}
        </p>

        {actionSuccess && (
          <div className="qf-alert qf-alert--ok" role="status">
            {actionSuccess}
          </div>
        )}
        {actionError && (
          <div className="qf-alert" role="alert">
            {actionError}
          </div>
        )}
        {loadError && (
          <div className="qf-alert" role="alert">
            {loadError}
          </div>
        )}

        {loading ? (
          <p className="qf-muted" aria-busy="true">
            {t.loadingLabel}
          </p>
        ) : offers.length === 0 ? (
          <p className="qf-muted" style={{ marginBottom: 0 }}>
            {t.offersEmpty}
          </p>
        ) : (
          <ul className="qf-list">
            {offers.map((offer) => {
              const id = offer.offerId ?? '';
              const remaining = secondsRemaining(offer.expiresAt, nowMs);
              const expired = remaining <= 0;
              return (
                <li key={id}>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: 8,
                      marginBottom: 6,
                    }}
                  >
                    <strong>
                      {offer.serviceName} ({offer.bookingCode})
                    </strong>
                    <span
                      className={
                        expired
                          ? 'qf-pill qf-pill--danger'
                          : remaining <= 5
                            ? 'qf-pill qf-pill--warn'
                            : 'qf-pill qf-pill--live'
                      }
                      aria-live="polite"
                    >
                      {expired ? t.offersExpiredLabel : `${remaining}${t.offersSecondsLeft}`}
                    </span>
                  </div>

                  <p style={{ margin: '4px 0' }}>{offer.issueDescription}</p>
                  <p className="qf-muted" style={{ margin: '4px 0' }}>
                    {offer.localitySummary}
                    {typeof offer.distanceMeters === 'number'
                      ? ` · ~${(offer.distanceMeters / 1000).toFixed(1)} km`
                      : ''}{' '}
                    · Wave {offer.waveNumber ?? 1}
                  </p>
                  <p className="qf-muted" style={{ margin: '4px 0 8px' }}>
                    {t.offersVisitFeeLabel}: <strong>{formatRupees(offer.visitFeePaise)}</strong>
                    {offer.visitFeeIsPlaceholder && ' (TEST MODE / PLACEHOLDER)'}
                  </p>

                  <div className="qf-field" style={{ marginBottom: 8 }}>
                    <input
                      aria-label={`${t.offersDeclineReasonPlaceholder} (${offer.bookingCode})`}
                      value={declineReasons[id] ?? ''}
                      onChange={(e) =>
                        setDeclineReasons((prev) => ({ ...prev, [id]: e.target.value }))
                      }
                      placeholder={t.offersDeclineReasonPlaceholder}
                    />
                  </div>

                  <div className="qf-actions" style={{ marginTop: 0 }}>
                    <button
                      type="button"
                      className="qf-button qf-button--auto"
                      disabled={expired || busyId === id}
                      onClick={() => void handleAccept(id)}
                    >
                      {t.offersAcceptButton}
                    </button>
                    <button
                      type="button"
                      className="qf-button qf-button--secondary"
                      disabled={busyId === id}
                      onClick={() => void handleDecline(id)}
                    >
                      {t.offersDeclineButton}
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>

      <section className="qf-card" aria-labelledby="jobs-heading">
        <h2 id="jobs-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
          {t.jobsActiveSection} ({jobs.length})
        </h2>

        {loading ? (
          <p className="qf-muted" aria-busy="true">
            {t.loadingLabel}
          </p>
        ) : jobs.length === 0 ? (
          <p className="qf-muted" style={{ marginBottom: 0 }}>
            {t.jobsEmpty}
          </p>
        ) : (
          <ul className="qf-list">
            {jobs.map((job) => {
              const id = job.requestId ?? '';
              const active = isActiveJobStatus(job.status);
              return (
                <li key={id}>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: 8,
                      marginBottom: 6,
                    }}
                  >
                    <strong>
                      {job.serviceName} ({job.bookingCode})
                    </strong>
                    <span className={active ? 'qf-pill qf-pill--live' : 'qf-pill'}>
                      {job.status}
                    </span>
                  </div>

                  <p style={{ margin: '4px 0' }}>{job.issueDescription}</p>
                  <p style={{ margin: '4px 0' }}>
                    <strong>{t.jobsAddressLabel}:</strong> {job.fullAddressLine}
                    {job.pincode ? ` — ${job.pincode}` : ''}
                  </p>
                  {job.landmark && (
                    <p className="qf-muted" style={{ margin: '2px 0' }}>
                      <strong>{t.jobsLandmarkLabel}:</strong> {job.landmark}
                    </p>
                  )}
                  <p style={{ margin: '4px 0' }}>
                    <strong>{t.jobsCustomerLabel}:</strong> {job.customerDisplayName ?? 'Customer'}{' '}
                    {job.customerPhoneE164 && (
                      <a href={`tel:${job.customerPhoneE164}`}>{job.customerPhoneE164}</a>
                    )}
                  </p>
                  <p className="qf-muted" style={{ margin: '4px 0 8px' }}>
                    {t.offersVisitFeeLabel}: <strong>{formatRupees(job.visitFeePaise)}</strong>
                    {job.visitFeeIsPlaceholder && ' (TEST MODE / PLACEHOLDER)'}
                  </p>

                  <div className="qf-actions">
                    {job.googleMapsNavigationUrl && (
                      <a
                        className="qf-button qf-button--secondary"
                        href={job.googleMapsNavigationUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        style={{ textDecoration: 'none' }}
                      >
                        {t.jobsNavigateGoogleMaps}
                      </a>
                    )}

                    {job.status === 'ASSIGNED' && (
                      <button
                        type="button"
                        className="qf-button qf-button--auto"
                        disabled={busyId === id}
                        onClick={() => void handleStatusUpdate(id, 'EN_ROUTE')}
                      >
                        {t.jobsMarkEnRoute}
                      </button>
                    )}

                    {job.status === 'EN_ROUTE' && (
                      <button
                        type="button"
                        className="qf-button qf-button--auto"
                        disabled={busyId === id}
                        onClick={() => void handleStatusUpdate(id, 'ARRIVED')}
                      >
                        {t.jobsMarkArrived}
                      </button>
                    )}

                    {(job.status === 'ASSIGNED' || job.status === 'EN_ROUTE') && (
                      <button
                        type="button"
                        className="qf-button qf-button--auto qf-button--danger"
                        disabled={busyId === id}
                        onClick={() => setCancelOpenJobId((prev) => (prev === id ? null : id))}
                      >
                        {t.jobsCancelToggle}
                      </button>
                    )}
                  </div>

                  {job.status === 'ARRIVED' && (
                    <p className="qf-muted" style={{ margin: '8px 0 0' }}>
                      {t.jobsPhase6Note}
                    </p>
                  )}

                  {cancelOpenJobId === id && (
                    <div
                      style={{
                        marginTop: 12,
                        paddingTop: 10,
                        borderTop: '1px solid var(--qf-border)',
                      }}
                    >
                      <div className="qf-field" style={{ marginBottom: 8 }}>
                        <label htmlFor={`cancel-reason-${id}`}>{t.jobsCancelReasonLabel}</label>
                        <input
                          id={`cancel-reason-${id}`}
                          value={cancelReason}
                          onChange={(e) => setCancelReason(e.target.value)}
                          placeholder={t.jobsCancelReasonPlaceholder}
                        />
                      </div>
                      <button
                        type="button"
                        className="qf-button qf-button--auto qf-button--danger"
                        disabled={busyId === id}
                        onClick={() => void handleCancelJob(id)}
                      >
                        {t.jobsCancelConfirmButton}
                      </button>
                    </div>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </>
  );
}
