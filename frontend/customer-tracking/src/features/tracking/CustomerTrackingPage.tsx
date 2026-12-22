import { Client } from '@stomp/stompjs';
import { useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { trackingApi, TrackingApiError, type CustomerTrackingViewDto } from '../../api/client';
import { CustomerTrackingMap } from '../../components/CustomerTrackingMap';
import { TRACKING_I18N, type TrackingCopy, type TrackingLocale } from '../../i18n/trackingI18n';

type WsState = 'CONNECTED' | 'RECONNECTING' | 'OFFLINE';

const WS_URL = import.meta.env.VITE_WS_URL ?? 'ws://localhost:8080/ws';

function formatTimestamp(iso?: string): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return (
    date.toLocaleString('en-IN', {
      timeZone: 'Asia/Kolkata',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false,
    }) + ' IST'
  );
}

function resolveStatusBadge(
  view: CustomerTrackingViewDto,
  copy: TrackingCopy
): { label: string; className: string } {
  if (
    !view.technicianFirstName &&
    (view.bookingStatus === 'CREATED' ||
      view.bookingStatus === 'DISPATCHING' ||
      view.bookingStatus === 'OFFERED' ||
      view.bookingStatus === 'REASSIGNING')
  ) {
    return { label: copy.badgeSearching, className: 'qf-pill qf-pill--warn' };
  }
  switch (view.locationStatus) {
    case 'LIVE':
      return { label: copy.badgeLive, className: 'qf-pill qf-pill--live' };
    case 'DEGRADED':
      return { label: copy.badgeDegraded, className: 'qf-pill qf-pill--warn' };
    case 'STALE':
      return { label: copy.badgeStale, className: 'qf-pill qf-pill--danger' };
    case 'OFFLINE':
      return { label: copy.badgeOffline, className: 'qf-pill qf-pill--danger' };
    default:
      return { label: copy.badgeUnavailable, className: 'qf-pill' };
  }
}

export function CustomerTrackingPage() {
  const { token } = useParams();
  const [locale, setLocale] = useState<TrackingLocale>('en');
  const copy = TRACKING_I18N[locale];

  const [view, setView] = useState<CustomerTrackingViewDto | null>(null);
  const [loading, setLoading] = useState(Boolean(token));
  const [errorKind, setErrorKind] = useState<'NONE' | 'EXPIRED' | 'REVOKED' | 'GENERIC'>('NONE');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [wsState, setWsState] = useState<WsState>('RECONNECTING');

  const loadSnapshot = useCallback(async () => {
    if (!token) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setErrorKind('NONE');
    setErrorMessage(null);
    try {
      const data = await trackingApi.getTrackingView(token, locale);
      setView(data);
    } catch (err) {
      setView(null);
      if (err instanceof TrackingApiError) {
        if (err.status === 410) {
          setErrorKind('REVOKED');
        } else if (err.status === 401 || err.status === 403 || err.status === 404) {
          setErrorKind('EXPIRED');
        } else {
          setErrorKind('GENERIC');
          setErrorMessage(err.message);
        }
      } else {
        setErrorKind('GENERIC');
        setErrorMessage(copy.errorHeading);
      }
    } finally {
      setLoading(false);
    }
  }, [token, locale, copy.errorHeading]);

  useEffect(() => {
    void loadSnapshot();
  }, [loadSnapshot]);

  // Real-time booking-scoped STOMP subscription with auto-reconnect
  useEffect(() => {
    const topic = view?.websocketTopic;
    if (!token || !topic) {
      return;
    }

    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      connectHeaders: {
        'X-Tracking-Token': token,
      },
      onConnect: () => {
        setWsState('CONNECTED');
        client.subscribe(
          topic,
          (frame) => {
            try {
              const incoming = JSON.parse(frame.body) as CustomerTrackingViewDto;
              if (
                incoming.bookingStatus === 'CANCELLED' ||
                incoming.bookingStatus === 'COMPLETED'
              ) {
                setView(null);
                setErrorKind('REVOKED');
                return;
              }
              // Keep selected language by refreshing localized copy when language differs
              if (incoming.language && incoming.language !== locale) {
                void loadSnapshot();
              } else {
                setView(incoming);
              }
            } catch {
              // Ignore malformed frames
            }
          },
          { 'X-Tracking-Token': token }
        );
      },
      onWebSocketClose: () => {
        setWsState('RECONNECTING');
      },
      onStompError: () => {
        setWsState('OFFLINE');
      },
    });

    try {
      client.activate();
    } catch {
      setWsState('OFFLINE');
    }

    return () => {
      void client.deactivate();
    };
  }, [token, view?.websocketTopic, locale, loadSnapshot]);

  const statusBadge = view ? resolveStatusBadge(view, copy) : null;
  const showReliableEta =
    Boolean(view?.etaReliable) &&
    view?.locationStatus === 'LIVE' &&
    typeof view?.estimatedMinutesMin === 'number' &&
    typeof view?.estimatedMinutesMax === 'number';
  const hasMapCoordinates =
    (typeof view?.technicianLatitude === 'number' &&
      typeof view?.technicianLongitude === 'number') ||
    (typeof view?.destinationLatitude === 'number' &&
      typeof view?.destinationLongitude === 'number');

  return (
    <>
      {(view?.testMode ?? true) && (
        <div className="qf-banner" role="status">
          {copy.testModeBanner}
        </div>
      )}

      <main className="qf-tracking-shell">
        <header className="qf-top-row">
          <h1 style={{ margin: 0, fontSize: '1.35rem' }}>{copy.pageTitle}</h1>
          <div className="qf-lang-controls">
            <label htmlFor="customer-track-lang" className="qf-muted">
              {copy.languageLabel}
            </label>
            <select
              id="customer-track-lang"
              value={locale}
              onChange={(e) => setLocale(e.target.value as TrackingLocale)}
              className="qf-select"
            >
              <option value="en">English</option>
              <option value="hi">हिन्दी</option>
              <option value="mr">मराठी</option>
            </select>
          </div>
        </header>

        {!token && (
          <section className="qf-card" aria-labelledby="no-token-heading">
            <h2 id="no-token-heading" style={{ marginTop: 0 }}>
              {copy.noTokenHeading}
            </h2>
            <p className="qf-muted">{copy.noTokenBody}</p>
            <p className="qf-muted" style={{ marginBottom: 0 }}>
              {copy.privacyNote}
            </p>
          </section>
        )}

        {token && loading && (
          <section className="qf-card" aria-busy="true">
            <p className="qf-muted" style={{ margin: 0 }}>
              {copy.loadingText}
            </p>
          </section>
        )}

        {token && !loading && errorKind === 'EXPIRED' && (
          <section className="qf-card" role="alert" aria-labelledby="expired-heading">
            <h2 id="expired-heading" style={{ marginTop: 0 }}>
              {copy.expiredHeading}
            </h2>
            <p className="qf-muted" style={{ marginBottom: 0 }}>
              {copy.expiredBody}
            </p>
          </section>
        )}

        {token && !loading && errorKind === 'REVOKED' && (
          <section className="qf-card" role="status" aria-labelledby="revoked-heading">
            <h2 id="revoked-heading" style={{ marginTop: 0 }}>
              {copy.revokedHeading}
            </h2>
            <p className="qf-muted" style={{ marginBottom: 0 }}>
              {copy.revokedBody}
            </p>
          </section>
        )}

        {token && !loading && errorKind === 'GENERIC' && (
          <section className="qf-card" role="alert" aria-labelledby="error-heading">
            <h2 id="error-heading" style={{ marginTop: 0 }}>
              {copy.errorHeading}
            </h2>
            {errorMessage && <p className="qf-muted">{errorMessage}</p>}
            <button type="button" className="qf-button" onClick={() => void loadSnapshot()}>
              {copy.retryButton}
            </button>
          </section>
        )}

        {token && !loading && view && (
          <>
            {(view.translationNeedsReview || locale !== 'en') && (
              <div className="qf-notice" role="status">
                <strong>{copy.needsReviewBadge}</strong>
              </div>
            )}

            <section className="qf-card" aria-labelledby="status-message-heading">
              <div className="qf-status-bar">
                {statusBadge && <span className={statusBadge.className}>{statusBadge.label}</span>}
                <span
                  className={
                    wsState === 'CONNECTED'
                      ? 'qf-pill qf-pill--live'
                      : wsState === 'RECONNECTING'
                        ? 'qf-pill qf-pill--warn'
                        : 'qf-pill'
                  }
                  role="status"
                >
                  {wsState === 'CONNECTED'
                    ? copy.wsConnected
                    : wsState === 'RECONNECTING'
                      ? copy.wsReconnecting
                      : copy.wsOffline}
                </span>
                <button
                  type="button"
                  className="qf-button qf-button--secondary"
                  onClick={() => void loadSnapshot()}
                >
                  {copy.refreshButton}
                </button>
              </div>

              <h2 id="status-message-heading" style={{ margin: '12px 0 8px', fontSize: '1.15rem' }}>
                {view.statusMessage}
              </h2>

              <dl className="qf-meta-grid">
                <div>
                  <dt>{copy.bookingLabel}</dt>
                  <dd>
                    {view.bookingCode} ({view.bookingStatus})
                  </dd>
                </div>
                <div>
                  <dt>{copy.serviceLabel}</dt>
                  <dd>{view.serviceName}</dd>
                </div>
                {view.technicianFirstName && (
                  <div>
                    <dt>{copy.technicianLabel}</dt>
                    <dd>{view.technicianFirstName}</dd>
                  </div>
                )}
                {view.localitySummary && (
                  <div>
                    <dt>{copy.localityLabel}</dt>
                    <dd>{view.localitySummary}</dd>
                  </div>
                )}
                <div>
                  <dt>{copy.lastUpdatedLabel}</dt>
                  <dd>{formatTimestamp(view.lastUpdatedAt)}</dd>
                </div>
                {typeof view.accuracyMeters === 'number' && (
                  <div>
                    <dt>{copy.accuracyLabel}</dt>
                    <dd>±{Math.round(view.accuracyMeters)} m</dd>
                  </div>
                )}
              </dl>

              {showReliableEta && (
                <div className="qf-eta-box" role="status">
                  <div style={{ fontWeight: 700 }}>
                    {copy.etaHeading}: {view.estimatedMinutesMin}–{view.estimatedMinutesMax}{' '}
                    {copy.etaMinutesSuffix}
                  </div>
                  <div className="qf-muted">{copy.etaApproxNote}</div>
                </div>
              )}
            </section>

            <section className="qf-card" style={{ marginTop: 16 }}>
              {hasMapCoordinates ? (
                <CustomerTrackingMap view={view} />
              ) : (
                <p className="qf-muted" style={{ margin: 0 }}>
                  {copy.mapNoLocationNote}
                </p>
              )}
            </section>

            <p className="qf-muted" style={{ marginTop: 14, textAlign: 'center' }}>
              {copy.privacyNote}
            </p>
          </>
        )}
      </main>
    </>
  );
}
