import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useI18n } from '../../i18n/useI18n';
import { useLocationTracker } from '../location/useLocationTracker';

function formatDateTime(iso?: string): string {
  if (!iso) return '—';
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString();
}

export function DashboardPage() {
  const { t } = useI18n();
  const {
    profile,
    presence,
    loading,
    actionBusy,
    networkLost,
    locationError,
    poorAccuracyMeters,
    startGoOnline,
    goOffline,
    pauseAvailability,
    resumeAvailability,
    renewSession,
  } = useLocationTracker();

  const [showConsent, setShowConsent] = useState(false);

  const isOnline = Boolean(presence?.online);
  const isPaused = presence?.status === 'PAUSED';
  const canGoOnline = profile?.eligibility?.canGoOnline ?? true;
  const blockingReasons = profile?.eligibility?.blockingReasons ?? [];
  const completionPct = profile?.profileCompletionPercent ?? 0;

  // Never claim LIVE while network is down
  const displayedLocationState = networkLost
    ? 'RECONNECTING (NOT LIVE)'
    : (presence?.locationState ?? 'STOPPED');

  const locationPillClass = networkLost
    ? 'qf-pill qf-pill--danger'
    : displayedLocationState === 'LIVE'
      ? 'qf-pill qf-pill--live'
      : displayedLocationState === 'DEGRADED'
        ? 'qf-pill qf-pill--warn'
        : displayedLocationState === 'STALE' ||
            displayedLocationState === 'PERMISSION_DENIED' ||
            displayedLocationState === 'GPS_UNAVAILABLE'
          ? 'qf-pill qf-pill--danger'
          : 'qf-pill';

  const handleConfirmOnline = () => {
    setShowConsent(false);
    startGoOnline();
  };

  return (
    <>
      <section className="qf-card" aria-labelledby="availability-heading">
        <h2 id="availability-heading" style={{ marginTop: 0, fontSize: '1.1rem' }}>
          {t.availabilityHeading}
        </h2>

        {loading && <p className="qf-muted">{t.loadingLabel}</p>}

        {locationError && (
          <div className="qf-alert" role="alert">
            {locationError}
          </div>
        )}

        {poorAccuracyMeters !== null && !networkLost && (
          <div className="qf-alert qf-alert--warn" role="status">
            {t.errPoorAccuracy} ({Math.round(poorAccuracyMeters)} m)
          </div>
        )}

        <div className="qf-grid-2" style={{ marginBottom: 12 }}>
          <div>
            <div className="qf-muted">{t.presenceStatusLabel}</div>
            <span className={isOnline ? 'qf-pill qf-pill--live' : 'qf-pill'}>
              {presence?.status ?? 'OFFLINE'}
            </span>
          </div>
          <div>
            <div className="qf-muted">{t.locationStateLabel}</div>
            <span className={locationPillClass} data-testid="dashboard-location-state">
              {displayedLocationState}
            </span>
          </div>
        </div>

        {isOnline && presence?.onlineUntil && (
          <p className="qf-muted" style={{ margin: '0 0 12px' }}>
            {t.sessionExpiresAt}: <strong>{formatDateTime(presence.onlineUntil)}</strong>
          </p>
        )}

        {!isOnline && blockingReasons.length > 0 && (
          <div className="qf-alert qf-alert--warn" role="status">
            <strong>{t.notEligibleTitle}</strong>
            <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
              {blockingReasons.map((reason) => (
                <li key={reason}>{reason}</li>
              ))}
            </ul>
            <div style={{ marginTop: 8 }}>
              <Link to="/profile">{t.navProfile}</Link>
            </div>
          </div>
        )}

        {!isOnline && showConsent && (
          <div className="qf-alert qf-alert--ok" role="region" aria-label={t.consentTitle}>
            <strong>{t.consentTitle}</strong>
            <p style={{ margin: '6px 0' }}>{t.consentBody}</p>
            <p style={{ margin: '0 0 10px', fontSize: '0.82rem' }}>{t.consentLimitation}</p>
            <div className="qf-actions">
              <button
                type="button"
                className="qf-button qf-button--auto"
                disabled={actionBusy}
                onClick={handleConfirmOnline}
              >
                {t.consentActionStart}
              </button>
              <button
                type="button"
                className="qf-button qf-button--secondary"
                onClick={() => setShowConsent(false)}
              >
                Cancel
              </button>
            </div>
          </div>
        )}

        <div className="qf-actions">
          {!isOnline ? (
            <button
              type="button"
              className="qf-button qf-button--auto"
              disabled={actionBusy || !canGoOnline}
              onClick={() => setShowConsent(true)}
            >
              {t.goOnline}
            </button>
          ) : (
            <>
              <button
                type="button"
                className="qf-button qf-button--auto qf-button--danger"
                disabled={actionBusy}
                onClick={() => void goOffline()}
              >
                {t.goOffline}
              </button>
              {isPaused ? (
                <button
                  type="button"
                  className="qf-button qf-button--secondary"
                  disabled={actionBusy}
                  onClick={() => void resumeAvailability()}
                >
                  {t.resumeAvailability}
                </button>
              ) : (
                <button
                  type="button"
                  className="qf-button qf-button--secondary"
                  disabled={actionBusy}
                  onClick={() => void pauseAvailability()}
                >
                  {t.pauseAvailability}
                </button>
              )}
              <button
                type="button"
                className="qf-button qf-button--secondary"
                disabled={actionBusy}
                onClick={() => void renewSession()}
              >
                {t.renewSession}
              </button>
            </>
          )}
        </div>
      </section>

      <section className="qf-card" aria-labelledby="completion-heading">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <h2 id="completion-heading" style={{ margin: 0, fontSize: '1rem' }}>
            {t.profileCompletion}
          </h2>
          <strong>{completionPct}%</strong>
        </div>
        <div
          className="qf-progress"
          role="progressbar"
          aria-valuenow={completionPct}
          aria-valuemin={0}
          aria-valuemax={100}
        >
          <div className="qf-progress__fill" style={{ width: `${completionPct}%` }} />
        </div>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span className="qf-muted">{profile?.verificationStatus ?? 'PENDING'}</span>
          <Link to="/profile">{t.navProfile}</Link>
        </div>
      </section>

      <div className="qf-grid-2">
        <section className="qf-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>{t.summaryActiveJobTitle}</h2>
          <p className="qf-muted" style={{ margin: '0 0 8px' }}>
            {t.offersPlaceholderBody}
          </p>
          <Link to="/offers">{t.offersGoToScreen}</Link>
        </section>

        <section className="qf-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>{t.summaryPendingOffersTitle}</h2>
          <p className="qf-muted" style={{ margin: '0 0 8px' }}>
            {t.offersLocalityOnlyNote}
          </p>
          <Link to="/offers">{t.offersGoToScreen}</Link>
        </section>

        <section className="qf-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>{t.summaryWeeklyDuesTitle}</h2>
          <p className="qf-muted" style={{ margin: 0 }}>
            {t.testModeNotice}
          </p>
        </section>
      </div>
    </>
  );
}
