import { Client } from '@stomp/stompjs';
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type AdminLiveMapResponseDto,
  type AdminMapTechnicianDto,
  type AdminOpenRequestSummaryDto,
  type AdminRequestDetailDto,
} from '../../api/client';
import { formatInstant, formatPaise } from '../../utils/format';
import { LeafletOperationsMap } from './LeafletOperationsMap';
import { LIVE_MAP_I18N, type AdminMapLocale } from './liveMapI18n';

type ConnectionState = 'CONNECTED' | 'RECONNECTING' | 'DISCONNECTED';

interface AdminLiveEvent {
  eventType?: 'TECHNICIAN_LOCATION' | 'BOOKING_STATUS';
  technicianId?: string;
  online?: boolean;
  presenceStatus?: string;
  locationState?: string;
  locationMode?: string;
  stale?: boolean;
  latitude?: number | null;
  longitude?: number | null;
  accuracyMeters?: number | null;
  lastUpdatedAt?: string | null;
}

const WS_URL = import.meta.env.VITE_WS_URL ?? 'ws://localhost:8080/ws';

function badgeForTech(
  tech: AdminMapTechnicianDto,
  copy: (typeof LIVE_MAP_I18N)[AdminMapLocale]
): { label: string; className: string } {
  if (!tech.online) {
    return { label: copy.badgeOffline, className: 'qf-badge qf-badge--muted' };
  }
  if (tech.stale || tech.locationState === 'STALE') {
    return { label: copy.badgeStale, className: 'qf-badge qf-badge--danger' };
  }
  if (tech.locationState === 'DEGRADED') {
    return { label: copy.badgeDegraded, className: 'qf-badge qf-badge--warning' };
  }
  return { label: copy.badgeLive, className: 'qf-badge qf-badge--ok' };
}

function badgeClassForRequestStatus(status: string | undefined): string {
  switch (status) {
    case 'NO_TECHNICIAN':
      return 'qf-badge qf-badge--danger';
    case 'ASSIGNED':
    case 'EN_ROUTE':
    case 'ARRIVED':
      return 'qf-badge qf-badge--ok';
    case 'OFFERED':
    case 'DISPATCHING':
    case 'REASSIGNING':
      return 'qf-badge qf-badge--warning';
    default:
      return 'qf-badge qf-badge--muted';
  }
}

export function LiveOperationsMapPage() {
  const [locale, setLocale] = useState<AdminMapLocale>('en');
  const copy = LIVE_MAP_I18N[locale];

  const [snapshot, setSnapshot] = useState<AdminLiveMapResponseDto | null>(null);
  const [alerts, setAlerts] = useState<AdminOpenRequestSummaryDto[]>([]);
  const [selectedRequestId, setSelectedRequestId] = useState<string | null>(null);
  const [selectedDetail, setSelectedDetail] = useState<AdminRequestDetailDto | null>(null);

  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [connectionState, setConnectionState] = useState<ConnectionState>('RECONNECTING');

  const [assignTechId, setAssignTechId] = useState('');
  const [assignReason, setAssignReason] = useState('');
  const [assignBusy, setAssignBusy] = useState(false);
  const [retryBusyId, setRetryBusyId] = useState<string | null>(null);

  const selectedRequestIdRef = useRef<string | null>(null);
  useEffect(() => {
    selectedRequestIdRef.current = selectedRequestId;
  }, [selectedRequestId]);

  const loadSnapshot = useCallback(async () => {
    setLoadError(null);
    try {
      const [mapData, alertRows] = await Promise.all([
        adminApi.getLiveMap(),
        adminApi.listNoTechnicianAlerts().catch(() => [] as AdminOpenRequestSummaryDto[]),
      ]);
      setSnapshot(mapData);
      setAlerts(alertRows);
    } catch (err) {
      setLoadError(formatApiError(err, copy.loadErrorFallback));
    } finally {
      setLoading(false);
    }
  }, [copy.loadErrorFallback]);

  const loadRequestDetail = useCallback(async (requestId: string) => {
    setSelectedRequestId(requestId);
    setDetailLoading(true);
    setActionError(null);
    try {
      const detail = await adminApi.getDispatchRequestDetail(requestId);
      setSelectedDetail(detail);
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to load dispatch request details.'));
    } finally {
      setDetailLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSnapshot();
  }, [loadSnapshot]);

  // STOMP WebSocket real-time updates with automatic reconnect
  useEffect(() => {
    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        setConnectionState('CONNECTED');
        client.subscribe('/topic/admin/live-operations', (frame) => {
          try {
            const payload = JSON.parse(frame.body) as AdminLiveEvent;
            if (payload.eventType === 'TECHNICIAN_LOCATION' && payload.technicianId) {
              setSnapshot((prev) => {
                if (!prev) return prev;
                const updatedTechs = (prev.technicians ?? []).map((t) =>
                  t.technicianId === payload.technicianId
                    ? {
                        ...t,
                        online: payload.online ?? t.online,
                        presenceStatus: payload.presenceStatus ?? t.presenceStatus,
                        locationState: payload.locationState ?? t.locationState,
                        locationMode: payload.locationMode ?? t.locationMode,
                        stale: payload.stale ?? t.stale,
                        latitude:
                          payload.latitude !== undefined
                            ? (payload.latitude ?? undefined)
                            : t.latitude,
                        longitude:
                          payload.longitude !== undefined
                            ? (payload.longitude ?? undefined)
                            : t.longitude,
                        accuracyMeters:
                          payload.accuracyMeters !== undefined
                            ? (payload.accuracyMeters ?? undefined)
                            : t.accuracyMeters,
                        lastUpdatedAt:
                          payload.lastUpdatedAt !== undefined
                            ? (payload.lastUpdatedAt ?? undefined)
                            : t.lastUpdatedAt,
                      }
                    : t
                );
                return { ...prev, technicians: updatedTechs };
              });
            } else if (payload.eventType === 'BOOKING_STATUS') {
              void loadSnapshot();
              if (selectedRequestIdRef.current) {
                void loadRequestDetail(selectedRequestIdRef.current);
              }
            }
          } catch {
            // Ignore malformed realtime frame
          }
        });
      },
      onWebSocketClose: () => {
        setConnectionState('RECONNECTING');
      },
      onStompError: () => {
        setConnectionState('DISCONNECTED');
      },
    });

    try {
      client.activate();
    } catch {
      setConnectionState('DISCONNECTED');
    }

    return () => {
      void client.deactivate();
    };
  }, [loadRequestDetail, loadSnapshot]);

  const handleManualAssign = async (event: FormEvent) => {
    event.preventDefault();
    if (!selectedDetail?.requestId) return;
    setActionError(null);
    setActionSuccess(null);

    if (!assignTechId) {
      setActionError(copy.assignTechRequired);
      return;
    }
    if (assignReason.trim().length < 3) {
      setActionError(copy.assignReasonRequired);
      return;
    }

    setAssignBusy(true);
    try {
      const updated = await adminApi.manualAssignTechnician(selectedDetail.requestId, {
        technicianId: assignTechId,
        reason: assignReason.trim(),
      });
      setSelectedDetail(updated);
      setAssignReason('');
      setActionSuccess(
        `Manually assigned ${updated.assignedTechnicianName ?? 'technician'} to ${updated.bookingCode} (audit logged).`
      );
      await loadSnapshot();
    } catch (err) {
      setActionError(formatApiError(err, 'Manual assignment failed.'));
    } finally {
      setAssignBusy(false);
    }
  };

  const handleRetryDispatch = async (requestId: string) => {
    setRetryBusyId(requestId);
    setActionError(null);
    setActionSuccess(null);
    try {
      const updated = await adminApi.retryNoTechnicianDispatch(requestId);
      if (selectedRequestId === requestId) {
        setSelectedDetail(updated);
      }
      setActionSuccess(`Restarted dispatch waves for ${updated.bookingCode} (audit logged).`);
      await loadSnapshot();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to retry dispatch.'));
    } finally {
      setRetryBusyId(null);
    }
  };

  const technicians = snapshot?.technicians ?? [];
  const openRequests = snapshot?.openRequests ?? [];

  return (
    <section aria-labelledby="live-map-heading">
      <div className="qf-live-header">
        <div>
          <h2 id="live-map-heading" style={{ margin: 0 }}>
            {copy.heading}
          </h2>
          <p className="qf-muted" style={{ margin: '4px 0 0' }}>
            {copy.subtitle}
          </p>
        </div>

        <div className="qf-live-controls">
          <label htmlFor="live-map-lang" className="qf-muted" style={{ fontWeight: 600 }}>
            {copy.languageLabel}
          </label>
          <select
            id="live-map-lang"
            value={locale}
            onChange={(e) => setLocale(e.target.value as AdminMapLocale)}
            className="qf-select-compact"
          >
            <option value="en">English</option>
            <option value="hi">हिन्दी (NEEDS_REVIEW)</option>
            <option value="mr">मराठी (NEEDS_REVIEW)</option>
          </select>

          <span
            className={
              connectionState === 'CONNECTED'
                ? 'qf-badge qf-badge--ok'
                : connectionState === 'RECONNECTING'
                  ? 'qf-badge qf-badge--warning'
                  : 'qf-badge qf-badge--danger'
            }
            role="status"
          >
            {connectionState === 'CONNECTED'
              ? copy.wsConnected
              : connectionState === 'RECONNECTING'
                ? copy.wsReconnecting
                : copy.wsDisconnected}
          </span>

          <button
            type="button"
            className="qf-button qf-button--secondary qf-button--small"
            onClick={() => void loadSnapshot()}
          >
            {copy.refreshButton}
          </button>
        </div>
      </div>

      {locale !== 'en' && (
        <div className="qf-notice" role="status">
          <strong>{copy.needsReviewBadge}</strong>
        </div>
      )}

      <p className="qf-muted" style={{ marginTop: 0 }}>
        {copy.auditNotice}
      </p>

      {actionSuccess && (
        <div className="qf-success" role="status">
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
        <div className="qf-panel" aria-busy="true">
          {copy.loadingLabel}
        </div>
      ) : (
        <>
          <div className="qf-grid" style={{ marginBottom: '20px' }}>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statOnline}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700 }}>
                {snapshot?.onlineCount ?? 0}
              </div>
            </div>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statLive}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700, color: '#065f46' }}>
                {snapshot?.liveCount ?? 0}
              </div>
            </div>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statDegraded}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700, color: '#92400e' }}>
                {snapshot?.degradedCount ?? 0}
              </div>
            </div>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statStale}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700, color: '#991b1b' }}>
                {snapshot?.staleCount ?? 0}
              </div>
            </div>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statOpenRequests}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700 }}>
                {snapshot?.openRequestsCount ?? 0}
              </div>
            </div>
            <div className="qf-stat-card">
              <div className="qf-muted">{copy.statAlerts}</div>
              <div style={{ fontSize: '1.6rem', fontWeight: 700, color: '#b91c1c' }}>
                {alerts.length}
              </div>
            </div>
          </div>

          <div className="qf-panel">
            <h3 style={{ marginTop: 0 }}>
              {copy.alertQueueHeading} ({alerts.length})
            </h3>
            {alerts.length === 0 ? (
              <div className="qf-empty">{copy.alertQueueEmpty}</div>
            ) : (
              <div className="qf-table-wrap">
                <table className="qf-table">
                  <thead>
                    <tr>
                      <th>Booking</th>
                      <th>Service &amp; Locality</th>
                      <th>Waves / Escalated At</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {alerts.map((alert) => (
                      <tr key={alert.requestId}>
                        <td>
                          <strong>{alert.bookingCode}</strong>
                          <div>
                            <span className="qf-badge qf-badge--danger">NO_TECHNICIAN</span>
                          </div>
                        </td>
                        <td>
                          <div>{alert.serviceName}</div>
                          <div className="qf-muted">{alert.localitySummary}</div>
                        </td>
                        <td>
                          <div>Wave {alert.currentWave ?? 0}</div>
                          <div className="qf-muted">{formatInstant(alert.noTechnicianAt)}</div>
                        </td>
                        <td>
                          <div className="qf-actions-row" style={{ marginTop: 0 }}>
                            {alert.requestId && (
                              <>
                                <button
                                  type="button"
                                  className="qf-button qf-button--small"
                                  onClick={() => void loadRequestDetail(alert.requestId!)}
                                >
                                  {copy.inspectAndAssign}
                                </button>
                                <button
                                  type="button"
                                  className="qf-button qf-button--secondary qf-button--small"
                                  disabled={retryBusyId === alert.requestId}
                                  onClick={() => void handleRetryDispatch(alert.requestId!)}
                                >
                                  {copy.retryDispatch}
                                </button>
                              </>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="qf-panel">
            <h3 style={{ marginTop: 0 }}>{copy.mapHeading}</h3>
            <p className="qf-muted" style={{ marginTop: 0 }}>
              {copy.mapLegend}
            </p>
            <LeafletOperationsMap
              technicians={technicians}
              openRequests={openRequests}
              selectedRequestId={selectedRequestId}
              onSelectRequest={(reqId) => void loadRequestDetail(reqId)}
            />
          </div>

          <div className="qf-live-split">
            <div className="qf-panel">
              <h3 style={{ marginTop: 0 }}>
                {copy.openRequestsHeading} ({openRequests.length})
              </h3>
              {openRequests.length === 0 ? (
                <div className="qf-empty">{copy.noOpenRequests}</div>
              ) : (
                <div className="qf-table-wrap">
                  <table className="qf-table">
                    <thead>
                      <tr>
                        <th>Booking &amp; Status</th>
                        <th>Service &amp; Wave</th>
                        <th>Assigned Tech</th>
                        <th>Inspect</th>
                      </tr>
                    </thead>
                    <tbody>
                      {openRequests.map((req) => (
                        <tr key={req.requestId}>
                          <td>
                            <strong>{req.bookingCode}</strong>
                            <div>
                              <span className={badgeClassForRequestStatus(req.status)}>
                                {req.status}
                              </span>
                            </div>
                          </td>
                          <td>
                            <div>{req.serviceName}</div>
                            <div className="qf-muted">
                              Wave {req.currentWave ?? 0} · {req.localitySummary}
                            </div>
                          </td>
                          <td>{req.assignedTechnicianName ?? 'Unassigned'}</td>
                          <td>
                            {req.requestId && (
                              <button
                                type="button"
                                className="qf-button qf-button--secondary qf-button--small"
                                onClick={() => void loadRequestDetail(req.requestId!)}
                              >
                                Details
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="qf-panel">
              <h3 style={{ marginTop: 0 }}>{copy.detailHeading}</h3>
              {detailLoading ? (
                <p aria-busy="true">{copy.loadingLabel}</p>
              ) : !selectedDetail ? (
                <div className="qf-empty">{copy.selectRequestHint}</div>
              ) : (
                <div>
                  <div className="qf-kv-list">
                    <div className="qf-kv-row">
                      <dt>Booking</dt>
                      <dd>
                        {selectedDetail.bookingCode}{' '}
                        <span className={badgeClassForRequestStatus(selectedDetail.status)}>
                          {selectedDetail.status}
                        </span>
                      </dd>
                    </div>
                    <div className="qf-kv-row">
                      <dt>Service &amp; Visit Fee</dt>
                      <dd>
                        {selectedDetail.serviceName} · {formatPaise(selectedDetail.visitFeePaise)}
                      </dd>
                    </div>
                    <div className="qf-kv-row">
                      <dt>Locality / Address</dt>
                      <dd>{selectedDetail.fullAddressLine || selectedDetail.localitySummary}</dd>
                    </div>
                    <div className="qf-kv-row">
                      <dt>Current Wave / Assigned</dt>
                      <dd>
                        Wave {selectedDetail.currentWave ?? 0} ·{' '}
                        {selectedDetail.assignedTechnicianName ?? 'Unassigned'}
                      </dd>
                    </div>
                  </div>

                  <h4>
                    {copy.offerHistoryHeading} ({selectedDetail.offers?.length ?? 0})
                  </h4>
                  {(selectedDetail.offers ?? []).length === 0 ? (
                    <p className="qf-muted">{copy.noOffersYet}</p>
                  ) : (
                    <div className="qf-table-wrap">
                      <table className="qf-table">
                        <thead>
                          <tr>
                            <th>Technician</th>
                            <th>Wave / Dist</th>
                            <th>Status &amp; Channel</th>
                            <th>Offered / Responded</th>
                          </tr>
                        </thead>
                        <tbody>
                          {(selectedDetail.offers ?? []).map((offer) => (
                            <tr key={offer.offerId}>
                              <td>{offer.technicianName}</td>
                              <td>
                                W{offer.waveNumber} ·{' '}
                                {typeof offer.distanceMeters === 'number'
                                  ? `${offer.distanceMeters} m`
                                  : 'n/a'}{' '}
                                {offer.usedLiveGps ? '(LIVE GPS)' : '(Base)'}
                              </td>
                              <td>
                                <strong>{offer.status}</strong>
                                {offer.responseChannel && (
                                  <div className="qf-muted">{offer.responseChannel}</div>
                                )}
                                {offer.declineReason && (
                                  <div className="qf-muted">{offer.declineReason}</div>
                                )}
                              </td>
                              <td>
                                <div className="qf-muted">{formatInstant(offer.offeredAt)}</div>
                                <div className="qf-muted">{formatInstant(offer.respondedAt)}</div>
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}

                  {selectedDetail.status !== 'ASSIGNED' &&
                    selectedDetail.status !== 'EN_ROUTE' &&
                    selectedDetail.status !== 'ARRIVED' &&
                    selectedDetail.status !== 'CANCELLED' && (
                      <form
                        onSubmit={(e) => void handleManualAssign(e)}
                        style={{
                          marginTop: '16px',
                          paddingTop: '12px',
                          borderTop: '1px solid var(--qf-border)',
                        }}
                        noValidate
                      >
                        <h4 style={{ marginTop: 0 }}>{copy.manualAssignHeading}</h4>
                        <div className="qf-field">
                          <label htmlFor="manual-assign-tech">{copy.selectTechnicianLabel}</label>
                          <select
                            id="manual-assign-tech"
                            value={assignTechId}
                            onChange={(e) => setAssignTechId(e.target.value)}
                          >
                            <option value="">{copy.chooseTechnicianPlaceholder}</option>
                            {technicians.map((t) => (
                              <option key={t.technicianId} value={t.technicianId}>
                                {t.displayName} ({t.presenceStatus} · {t.locationState})
                              </option>
                            ))}
                          </select>
                        </div>
                        <div className="qf-field">
                          <label htmlFor="manual-assign-reason">{copy.assignReasonLabel}</label>
                          <input
                            id="manual-assign-reason"
                            value={assignReason}
                            onChange={(e) => setAssignReason(e.target.value)}
                            placeholder={copy.assignReasonPlaceholder}
                          />
                        </div>
                        <button className="qf-button" type="submit" disabled={assignBusy}>
                          {copy.assignSubmit}
                        </button>
                      </form>
                    )}
                </div>
              )}
            </div>
          </div>

          <div className="qf-panel">
            <h3 style={{ marginTop: 0 }}>
              {copy.techniciansHeading} ({technicians.length})
            </h3>
            {technicians.length === 0 ? (
              <div className="qf-empty">{copy.noTechnicians}</div>
            ) : (
              <div className="qf-table-wrap">
                <table className="qf-table">
                  <thead>
                    <tr>
                      <th>Technician</th>
                      <th>Freshness</th>
                      <th>Presence &amp; Mode</th>
                      <th>Accuracy</th>
                      <th>Last Updated</th>
                    </tr>
                  </thead>
                  <tbody>
                    {technicians.map((tech) => {
                      const badge = badgeForTech(tech, copy);
                      return (
                        <tr key={tech.technicianId}>
                          <td>
                            <strong>{tech.displayName}</strong>
                          </td>
                          <td>
                            <span className={badge.className}>{badge.label}</span>
                          </td>
                          <td>
                            {tech.presenceStatus} ·{' '}
                            <span className="qf-muted">{tech.locationMode}</span>
                          </td>
                          <td>
                            {typeof tech.accuracyMeters === 'number'
                              ? `±${Math.round(tech.accuracyMeters)} m`
                              : '—'}
                          </td>
                          <td className="qf-muted">{formatInstant(tech.lastUpdatedAt)}</td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
