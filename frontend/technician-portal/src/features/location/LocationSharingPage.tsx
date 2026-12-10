import { useI18n } from '../../i18n/useI18n';
import { useLocationTracker } from './useLocationTracker';

function formatTime(iso?: string): string {
  if (!iso) return '—';
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleTimeString();
}

export function LocationSharingPage() {
  const { t } = useI18n();
  const {
    profile,
    presence,
    actionBusy,
    watchActive,
    networkLost,
    pendingRetryCount,
    lastThrottled,
    locationError,
    poorAccuracyMeters,
    startGoOnline,
    goOffline,
    switchLocationMode,
  } = useLocationTracker();

  const isOnline = Boolean(presence?.online);
  const canGoOnline = profile?.eligibility?.canGoOnline ?? true;
  const waitingSeconds = presence?.waitingIntervalSeconds ?? 30;
  const enRouteSeconds = presence?.enRouteIntervalSeconds ?? 10;
  const staleSeconds = presence?.staleThresholdSeconds ?? 45;
  const currentMode = presence?.locationMode ?? 'WAITING';

  const displayedState = networkLost
    ? 'RECONNECTING (NOT LIVE)'
    : (presence?.locationState ?? 'STOPPED');

  return (
    <>
      <section className="qf-card" aria-labelledby="loc-heading">
        <h2 id="loc-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
          {t.locationHeading}
        </h2>
        <h3 style={{ fontSize: '0.95rem', marginBottom: 4 }}>{t.locationWhyHeading}</h3>
        <p className="qf-muted" style={{ marginTop: 0 }}>
          {t.consentBody}
        </p>
        <div className="qf-alert qf-alert--warn" style={{ marginBottom: 12 }}>
          {t.consentLimitation}
        </div>

        {locationError && (
          <div className="qf-alert" role="alert">
            {locationError}
          </div>
        )}

        {networkLost && (
          <div className="qf-alert" role="alert">
            {t.retryQueueNotice} ({pendingRetryCount})
          </div>
        )}

        {poorAccuracyMeters !== null && !networkLost && (
          <div className="qf-alert qf-alert--warn" role="status">
            {t.errPoorAccuracy} ({Math.round(poorAccuracyMeters)} m)
          </div>
        )}

        {lastThrottled && !networkLost && (
          <p className="qf-muted" style={{ marginBottom: 12 }}>
            {t.throttledNotice}
          </p>
        )}

        <div className="qf-actions">
          {!isOnline ? (
            <button
              type="button"
              className="qf-button qf-button--auto"
              disabled={actionBusy || !canGoOnline}
              onClick={startGoOnline}
            >
              {t.consentActionStart}
            </button>
          ) : (
            <button
              type="button"
              className="qf-button qf-button--auto qf-button--danger"
              disabled={actionBusy}
              onClick={() => void goOffline()}
            >
              {t.goOffline}
            </button>
          )}
        </div>
      </section>

      <section className="qf-card" aria-labelledby="mode-heading">
        <h3 id="mode-heading" style={{ marginTop: 0, fontSize: '1rem' }}>
          {t.locationModeHeading}
        </h3>
        <div className="qf-actions">
          <button
            type="button"
            className={
              currentMode === 'WAITING'
                ? 'qf-button qf-button--auto'
                : 'qf-button qf-button--secondary'
            }
            disabled={!isOnline || actionBusy}
            onClick={() => void switchLocationMode('WAITING')}
          >
            {t.modeWaiting} (~{waitingSeconds}s)
          </button>
          <button
            type="button"
            className={
              currentMode === 'EN_ROUTE'
                ? 'qf-button qf-button--auto'
                : 'qf-button qf-button--secondary'
            }
            disabled={!isOnline || actionBusy}
            onClick={() => void switchLocationMode('EN_ROUTE')}
          >
            {t.modeEnRoute} (~{enRouteSeconds}s)
          </button>
        </div>
      </section>

      <section className="qf-card" aria-labelledby="telemetry-heading">
        <h3 id="telemetry-heading" style={{ marginTop: 0, fontSize: '1rem' }}>
          {t.telemetryHeading}
        </h3>
        <div className="qf-grid-2">
          <div>
            <div className="qf-muted">{t.presenceStatusLabel}</div>
            <strong>{presence?.status ?? 'OFFLINE'}</strong>
          </div>
          <div>
            <div className="qf-muted">{t.locationStateLabel}</div>
            <strong data-testid="telemetry-location-state">{displayedState}</strong>
          </div>
          <div>
            <div className="qf-muted">{t.lastUpdated}</div>
            <strong>{formatTime(presence?.latestLocationAt)}</strong>
          </div>
          <div>
            <div className="qf-muted">{t.accuracyMeters}</div>
            <strong>
              {typeof presence?.latestAccuracyM === 'number'
                ? `${Math.round(presence.latestAccuracyM)} m`
                : '—'}
            </strong>
          </div>
        </div>
        <p className="qf-muted" style={{ margin: '12px 0 0' }}>
          Watch active: <strong>{watchActive ? 'YES' : 'NO'}</strong> · Stale threshold:{' '}
          <strong>{staleSeconds}s</strong>
        </p>
      </section>
    </>
  );
}
