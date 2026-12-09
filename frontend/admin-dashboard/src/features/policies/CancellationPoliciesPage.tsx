import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type CancellationPolicyResponse,
  type CreateCancellationPolicyRequest,
  type ServiceAreaResponse,
  type ServiceResponse,
} from '../../api/client';
import { PublishPreviewBox } from '../../components/PublishPreviewBox';
import {
  defaultEffectiveFromLocal,
  formatBps,
  formatInstant,
  formatPaise,
  localDateTimeToIso,
} from '../../utils/format';

type ActorType = CreateCancellationPolicyRequest['actorType'];

const ACTOR_LABELS: Record<ActorType, string> = {
  CUSTOMER_CANCELLATION: 'Customer Cancellation',
  CUSTOMER_NO_SHOW: 'Customer No-Show',
  TECHNICIAN_CANCELLATION: 'Technician Cancellation',
  TECHNICIAN_NO_SHOW: 'Technician No-Show',
};

export function CancellationPoliciesPage() {
  const [policies, setPolicies] = useState<CancellationPolicyResponse[]>([]);
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [areas, setAreas] = useState<ServiceAreaResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  // Form state
  const [actorType, setActorType] = useState<ActorType>('CUSTOMER_CANCELLATION');
  const [serviceId, setServiceId] = useState('');
  const [areaId, setAreaId] = useState('');
  const [feeEnabled, setFeeEnabled] = useState(false);
  const [freeWindowMinutes, setFreeWindowMinutes] = useState('0');
  const [noShowWaitMinutes, setNoShowWaitMinutes] = useState('15');
  const [lateFeeRupees, setLateFeeRupees] = useState('0');
  const [lateFeePctOfVisit, setLateFeePctOfVisit] = useState('50');
  const [reviewThreshold, setReviewThreshold] = useState('3');
  const [reviewWindowDays, setReviewWindowDays] = useState('7');
  const [notificationText, setNotificationText] = useState(
    'Cancellation fees are currently disabled; late events are recorded for manual review only.'
  );
  const [effectiveFrom, setEffectiveFrom] = useState(defaultEffectiveFromLocal);
  const [effectiveTo, setEffectiveTo] = useState('');
  const [requiresSecondApprover, setRequiresSecondApprover] = useState(false);
  const [changeReason, setChangeReason] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [previewReq, setPreviewReq] = useState<CreateCancellationPolicyRequest | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const [polRows, svcRows, areaRows] = await Promise.all([
        adminApi.listCancellationPolicies(),
        adminApi.listServices(),
        adminApi.listAreas(),
      ]);
      setPolicies(polRows);
      setServices(svcRows);
      setAreas(areaRows);
    } catch (err) {
      setLoadError(formatApiError(err, 'Unable to load cancellation policies.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handlePreparePreview = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    setActionError(null);

    const fromIso = localDateTimeToIso(effectiveFrom);
    if (!fromIso) {
      setValidationError('Provide a valid effective-from timestamp.');
      return;
    }
    const toIso = effectiveTo ? localDateTimeToIso(effectiveTo) : undefined;
    if (effectiveTo && (!toIso || new Date(toIso) <= new Date(fromIso))) {
      setValidationError('Effective-to must be strictly after effective-from.');
      return;
    }
    if (notificationText.trim().length < 5) {
      setValidationError('Notification text must be at least 5 characters.');
      return;
    }
    if (changeReason.trim().length < 3) {
      setValidationError('Mandatory change reason must be at least 3 characters.');
      return;
    }

    const lateFeeBps = Math.round((Number.parseFloat(lateFeePctOfVisit) || 0) * 100);
    if (lateFeeBps < 0 || lateFeeBps > 10000) {
      setValidationError('Late fee percentage of visit fee must be between 0% and 100%.');
      return;
    }

    const isTechActor =
      actorType === 'TECHNICIAN_CANCELLATION' || actorType === 'TECHNICIAN_NO_SHOW';

    setPreviewReq({
      actorType,
      serviceId: serviceId || undefined,
      areaId: areaId || undefined,
      feeEnabled,
      freeWindowMinutes: Math.max(0, Number.parseInt(freeWindowMinutes, 10) || 0),
      noShowWaitMinutes: Math.max(0, Number.parseInt(noShowWaitMinutes, 10) || 0),
      lateFeePaise: Math.max(0, Math.round((Number.parseFloat(lateFeeRupees) || 0) * 100)),
      lateFeeBpsOfVisitFee: lateFeeBps,
      techCancelReviewThreshold: isTechActor
        ? Math.max(1, Number.parseInt(reviewThreshold, 10) || 1)
        : undefined,
      techCancelReviewWindowDays: isTechActor
        ? Math.max(1, Number.parseInt(reviewWindowDays, 10) || 1)
        : undefined,
      notificationText: notificationText.trim(),
      effectiveFrom: fromIso,
      effectiveTo: toIso,
      requiresSecondApprover,
      changeReason: changeReason.trim(),
    });
  };

  const handlePublish = async () => {
    if (!previewReq) return;
    setSubmitting(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      const created = await adminApi.createCancellationPolicy(previewReq);
      setPreviewReq(null);
      setChangeReason('');
      setActionSuccess(
        `Published ${ACTOR_LABELS[created.actorType as ActorType]} policy v${created.version} (status: ${created.approvalStatus}).`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish cancellation policy.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleApprove = async (id: string) => {
    setActionError(null);
    setActionSuccess(null);
    try {
      const approved = await adminApi.approveCancellationPolicy(id, {
        approvalNote: 'Second Super Admin approval via Admin Dashboard',
      });
      setActionSuccess(
        `Approved cancellation policy v${approved.version} (${approved.actorType}).`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to approve cancellation policy.'));
    }
  };

  return (
    <section aria-labelledby="cancellation-heading">
      <h2 id="cancellation-heading" style={{ marginTop: 0 }}>
        Cancellation &amp; No-Show Rules
      </h2>
      <p className="qf-muted">
        Separate effective-dated policies for customer cancellation, customer no-show, technician
        cancellation, and technician no-show. All fees are <strong>DISABLED</strong> by default and
        strictly <code>RECORDED_MANUAL</code> (never auto-charged).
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

      <div className="qf-panel">
        <h3 style={{ marginTop: 0 }}>Create New Cancellation Policy Version (Super Admin)</h3>
        {validationError && (
          <div className="qf-alert" role="alert">
            {validationError}
          </div>
        )}
        <form onSubmit={handlePreparePreview} noValidate>
          <div className="qf-form-grid">
            <div className="qf-field">
              <label htmlFor="cancel-actor">Actor Policy Type</label>
              <select
                id="cancel-actor"
                value={actorType}
                onChange={(e) => setActorType(e.target.value as ActorType)}
              >
                {(Object.keys(ACTOR_LABELS) as ActorType[]).map((key) => (
                  <option key={key} value={key}>
                    {ACTOR_LABELS[key]}
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-service">Service Scope (Optional)</label>
              <select
                id="cancel-service"
                value={serviceId}
                onChange={(e) => setServiceId(e.target.value)}
              >
                <option value="">All Services</option>
                {services.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.slug}
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-area">Area Scope (Optional)</label>
              <select id="cancel-area" value={areaId} onChange={(e) => setAreaId(e.target.value)}>
                <option value="">All Areas</option>
                {areas.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name} ({a.pincode})
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-wait">No-Show Wait Time (Minutes)</label>
              <input
                id="cancel-wait"
                type="number"
                min={0}
                value={noShowWaitMinutes}
                onChange={(e) => setNoShowWaitMinutes(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-free">Free Window (Minutes)</label>
              <input
                id="cancel-free"
                type="number"
                min={0}
                value={freeWindowMinutes}
                onChange={(e) => setFreeWindowMinutes(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-pct">Suggested Fee (% of Visit Fee)</label>
              <input
                id="cancel-pct"
                type="number"
                min={0}
                max={100}
                value={lateFeePctOfVisit}
                onChange={(e) => setLateFeePctOfVisit(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-fixed">Fixed Late Fee (INR ₹)</label>
              <input
                id="cancel-fixed"
                type="number"
                min={0}
                value={lateFeeRupees}
                onChange={(e) => setLateFeeRupees(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-from">Effective From</label>
              <input
                id="cancel-from"
                type="datetime-local"
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="cancel-to">Effective To (Optional)</label>
              <input
                id="cancel-to"
                type="datetime-local"
                value={effectiveTo}
                onChange={(e) => setEffectiveTo(e.target.value)}
              />
            </div>
          </div>

          {(actorType === 'TECHNICIAN_CANCELLATION' || actorType === 'TECHNICIAN_NO_SHOW') && (
            <div className="qf-form-grid">
              <div className="qf-field">
                <label htmlFor="cancel-threshold">Admin Review Threshold (Events)</label>
                <input
                  id="cancel-threshold"
                  type="number"
                  min={1}
                  value={reviewThreshold}
                  onChange={(e) => setReviewThreshold(e.target.value)}
                />
              </div>
              <div className="qf-field">
                <label htmlFor="cancel-window">Review Window (Days)</label>
                <input
                  id="cancel-window"
                  type="number"
                  min={1}
                  value={reviewWindowDays}
                  onChange={(e) => setReviewWindowDays(e.target.value)}
                />
              </div>
            </div>
          )}

          <div className="qf-field">
            <label htmlFor="cancel-text">Customer / Technician Policy Notice</label>
            <textarea
              id="cancel-text"
              rows={2}
              value={notificationText}
              onChange={(e) => setNotificationText(e.target.value)}
            />
          </div>

          <div className="qf-form-grid">
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={feeEnabled}
                onChange={(e) => setFeeEnabled(e.target.checked)}
              />
              Enable recorded late fee (default: disabled; manual collection only)
            </label>
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={requiresSecondApprover}
                onChange={(e) => setRequiresSecondApprover(e.target.checked)}
              />
              Require second Super Admin approval
            </label>
          </div>

          <div className="qf-field">
            <label htmlFor="cancel-reason">Change Reason (Mandatory)</label>
            <input
              id="cancel-reason"
              value={changeReason}
              onChange={(e) => setChangeReason(e.target.value)}
              placeholder="Explain why this cancellation policy version is being published"
            />
          </div>

          <button className="qf-button" type="submit">
            Preview Before Publishing
          </button>
        </form>

        {previewReq && (
          <PublishPreviewBox
            title="Preview Cancellation Policy Version"
            submitting={submitting}
            summaryRows={[
              { label: 'Actor Type', value: ACTOR_LABELS[previewReq.actorType] },
              {
                label: 'Fee Status / Collection Mode',
                value: `${previewReq.feeEnabled ? 'ENABLED (Recorded)' : 'DISABLED'} · RECORDED_MANUAL`,
              },
              {
                label: 'No-Show Wait / Suggested Fee',
                value: `${previewReq.noShowWaitMinutes} min · ${formatBps(previewReq.lateFeeBpsOfVisitFee)} of visit fee / ${formatPaise(previewReq.lateFeePaise)}`,
              },
              {
                label: 'Effective Window',
                value: `${formatInstant(previewReq.effectiveFrom)} → ${formatInstant(previewReq.effectiveTo)}`,
              },
              { label: 'Change Reason', value: previewReq.changeReason ?? '—' },
            ]}
            onConfirm={() => void handlePublish()}
            onCancel={() => setPreviewReq(null)}
          />
        )}
      </div>

      <div className="qf-panel">
        <h3 style={{ marginTop: 0 }}>Cancellation Policy History ({policies.length})</h3>
        {loading ? (
          <p aria-busy="true">Loading cancellation policies…</p>
        ) : policies.length === 0 ? (
          <div className="qf-empty">No cancellation policies configured.</div>
        ) : (
          <div className="qf-table-wrap">
            <table className="qf-table">
              <thead>
                <tr>
                  <th>Actor &amp; Scope</th>
                  <th>Fee &amp; Guardrails</th>
                  <th>Version &amp; Effective Dates</th>
                  <th>Updated By &amp; Reason</th>
                  <th>Approval</th>
                </tr>
              </thead>
              <tbody>
                {policies.map((pol) => (
                  <tr key={pol.id}>
                    <td>
                      <strong>
                        {pol.actorType ? ACTOR_LABELS[pol.actorType as ActorType] : '—'}
                      </strong>
                      <div className="qf-muted">
                        {pol.serviceName} · {pol.areaName}
                      </div>
                      <div className="qf-muted">{pol.notificationText}</div>
                    </td>
                    <td>
                      <span
                        className={
                          pol.feeEnabled ? 'qf-badge qf-badge--warning' : 'qf-badge qf-badge--muted'
                        }
                      >
                        {pol.feeEnabled ? 'FEE ENABLED' : 'FEES DISABLED'}
                      </span>{' '}
                      <span className="qf-badge qf-badge--muted">{pol.collectionMode}</span>
                      <div className="qf-muted">
                        No-show wait: {pol.noShowWaitMinutes} min · Suggested:{' '}
                        {formatBps(pol.lateFeeBpsOfVisitFee)}
                      </div>
                      {pol.techCancelReviewThreshold != null && (
                        <div className="qf-muted">
                          Review trigger: {pol.techCancelReviewThreshold} in{' '}
                          {pol.techCancelReviewWindowDays} days
                        </div>
                      )}
                    </td>
                    <td>
                      <strong>v{pol.version}</strong>
                      <div className="qf-muted">From: {formatInstant(pol.effectiveFrom)}</div>
                      <div className="qf-muted">To: {formatInstant(pol.effectiveTo)}</div>
                    </td>
                    <td>
                      <div>{pol.changedByName}</div>
                      <div className="qf-muted">{pol.changeReason}</div>
                    </td>
                    <td>
                      <span
                        className={
                          pol.approvalStatus === 'APPROVED'
                            ? 'qf-badge qf-badge--ok'
                            : 'qf-badge qf-badge--warning'
                        }
                      >
                        {pol.approvalStatus}
                      </span>
                      {pol.approvalStatus === 'PENDING_SECOND_APPROVAL' && pol.id && (
                        <div style={{ marginTop: 6 }}>
                          <button
                            type="button"
                            className="qf-button qf-button--small"
                            onClick={() => void handleApprove(pol.id!)}
                          >
                            Approve (2nd Admin)
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
