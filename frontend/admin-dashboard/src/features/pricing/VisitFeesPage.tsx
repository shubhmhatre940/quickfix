import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type ServiceAreaResponse,
  type ServiceResponse,
  type UpsertVisitFeeRequest,
  type VisitFeeConfigResponse,
} from '../../api/client';
import { PublishPreviewBox } from '../../components/PublishPreviewBox';
import {
  defaultEffectiveFromLocal,
  formatInstant,
  formatPaise,
  localDateTimeToIso,
} from '../../utils/format';

export function VisitFeesPage() {
  const [fees, setFees] = useState<VisitFeeConfigResponse[]>([]);
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [areas, setAreas] = useState<ServiceAreaResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  // Form state
  const [serviceId, setServiceId] = useState('');
  const [areaId, setAreaId] = useState('');
  const [feeRupees, setFeeRupees] = useState('199');
  const [enabled, setEnabled] = useState(true);
  const [commissionable, setCommissionable] = useState(false);
  const [adjustableInQuote, setAdjustableInQuote] = useState(true);
  const [placeholderFee, setPlaceholderFee] = useState(true);
  const [displayNote, setDisplayNote] = useState(
    'PLACEHOLDER (TEST MODE): Paid directly to technician; adjusted against approved labour.'
  );
  const [effectiveFrom, setEffectiveFrom] = useState(defaultEffectiveFromLocal);
  const [effectiveTo, setEffectiveTo] = useState('');
  const [requiresSecondApprover, setRequiresSecondApprover] = useState(false);
  const [changeReason, setChangeReason] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [previewReq, setPreviewReq] = useState<{
    serviceId: string;
    payload: UpsertVisitFeeRequest;
  } | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const [feeRows, svcRows, areaRows] = await Promise.all([
        adminApi.listVisitFees(),
        adminApi.listServices(),
        adminApi.listAreas(),
      ]);
      setFees(feeRows);
      setServices(svcRows);
      setAreas(areaRows);
      const firstSvc = svcRows[0];
      if (firstSvc?.id && !serviceId) {
        setServiceId(firstSvc.id);
      }
    } catch (err) {
      setLoadError(formatApiError(err, 'Unable to load visiting fee configurations.'));
    } finally {
      setLoading(false);
    }
  }, [serviceId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const parsedPaise = Math.round((Number.parseFloat(feeRupees) || 0) * 100);

  const handlePreparePreview = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    setActionError(null);

    if (!serviceId) {
      setValidationError('Select a service.');
      return;
    }
    const numericRupees = Number.parseFloat(feeRupees);
    if (Number.isNaN(numericRupees) || numericRupees < 0) {
      setValidationError('Enter a valid non-negative visiting fee amount in Rupees.');
      return;
    }
    const fromIso = localDateTimeToIso(effectiveFrom);
    if (!fromIso) {
      setValidationError('Provide a valid effective-from date and time.');
      return;
    }
    const toIso = effectiveTo ? localDateTimeToIso(effectiveTo) : undefined;
    if (effectiveTo && (!toIso || new Date(toIso) <= new Date(fromIso))) {
      setValidationError('Effective-to must be strictly after effective-from.');
      return;
    }
    if (changeReason.trim().length < 3) {
      setValidationError('Mandatory change reason must be at least 3 characters.');
      return;
    }

    setPreviewReq({
      serviceId,
      payload: {
        areaId: areaId || undefined,
        visitingFeePaise: Math.round(numericRupees * 100),
        enabled,
        commissionable,
        visitFeeAdjustableInQuote: adjustableInQuote,
        placeholderFee,
        displayNote: displayNote.trim() || undefined,
        effectiveFrom: fromIso,
        effectiveTo: toIso,
        requiresSecondApprover,
        changeReason: changeReason.trim(),
      },
    });
  };

  const handlePublish = async () => {
    if (!previewReq) return;
    setSubmitting(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      const created = await adminApi.upsertVisitFee(previewReq.serviceId, previewReq.payload);
      setPreviewReq(null);
      setChangeReason('');
      setActionSuccess(
        `Published visiting fee v${created.version} (${formatPaise(created.visitingFeePaise)}) with status ${created.approvalStatus}.`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish visiting fee version.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleApprove = async (feeId: string) => {
    setActionError(null);
    setActionSuccess(null);
    try {
      const approved = await adminApi.approveVisitFee(feeId, {
        approvalNote: 'Approved via Admin Dashboard second-approver check',
      });
      setActionSuccess(`Approved visit fee v${approved.version} for ${approved.serviceName}.`);
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to approve visiting fee version.'));
    }
  };

  return (
    <section aria-labelledby="visit-fees-heading">
      <h2 id="visit-fees-heading" style={{ marginTop: 0 }}>
        Pricing &amp; Visiting Fees
      </h2>
      <div className="qf-notice" role="status">
        <strong>PLACEHOLDER / TEST MODE:</strong> Seeded visiting fees are testing placeholders.
        Customers pay the visiting fee directly to the technician; all amounts are stored in exact
        integer paise and are append-only versioned. Super Admin role is required to publish new
        versions.
      </div>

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
        <h3 style={{ marginTop: 0 }}>Publish New Effective-Dated Visiting Fee Version</h3>
        {validationError && (
          <div className="qf-alert" role="alert">
            {validationError}
          </div>
        )}
        <form onSubmit={handlePreparePreview} noValidate>
          <div className="qf-form-grid">
            <div className="qf-field">
              <label htmlFor="vf-service">Service</label>
              <select
                id="vf-service"
                value={serviceId}
                onChange={(e) => setServiceId(e.target.value)}
              >
                {services.map((svc) => (
                  <option key={svc.id} value={svc.id}>
                    {svc.slug}
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="vf-area">Service Area Override (Optional)</label>
              <select id="vf-area" value={areaId} onChange={(e) => setAreaId(e.target.value)}>
                <option value="">All Areas (Service Default)</option>
                {areas.map((area) => (
                  <option key={area.id} value={area.id}>
                    {area.name} ({area.pincode})
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="vf-amount">Visiting Fee (INR ₹)</label>
              <input
                id="vf-amount"
                type="number"
                min={0}
                step="1"
                value={feeRupees}
                onChange={(e) => setFeeRupees(e.target.value)}
              />
              <span className="qf-muted">Stored as integer: {parsedPaise} paise</span>
            </div>
            <div className="qf-field">
              <label htmlFor="vf-from">Effective From</label>
              <input
                id="vf-from"
                type="datetime-local"
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="vf-to">Effective To (Optional)</label>
              <input
                id="vf-to"
                type="datetime-local"
                value={effectiveTo}
                onChange={(e) => setEffectiveTo(e.target.value)}
              />
            </div>
          </div>

          <div className="qf-field">
            <label htmlFor="vf-note">Customer Display Note</label>
            <input
              id="vf-note"
              value={displayNote}
              onChange={(e) => setDisplayNote(e.target.value)}
            />
          </div>

          <div className="qf-form-grid">
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={enabled}
                onChange={(e) => setEnabled(e.target.checked)}
              />
              Visiting fee enabled
            </label>
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={adjustableInQuote}
                onChange={(e) => setAdjustableInQuote(e.target.checked)}
              />
              Adjusted against labour on approved quote
            </label>
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={commissionable}
                onChange={(e) => setCommissionable(e.target.checked)}
              />
              Include visiting fee in commission base
            </label>
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={placeholderFee}
                onChange={(e) => setPlaceholderFee(e.target.checked)}
              />
              Mark as PLACEHOLDER / TEST MODE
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
            <label htmlFor="vf-reason">Change Reason (Mandatory)</label>
            <input
              id="vf-reason"
              value={changeReason}
              onChange={(e) => setChangeReason(e.target.value)}
              placeholder="Explain why this visiting fee version is being published"
            />
          </div>

          <button className="qf-button" type="submit">
            Preview Before Publishing
          </button>
        </form>

        {previewReq && (
          <PublishPreviewBox
            title="Preview Visiting Fee Version"
            submitting={submitting}
            warningNote={
              previewReq.payload.placeholderFee
                ? 'This fee is labelled PLACEHOLDER / TEST MODE.'
                : undefined
            }
            summaryRows={[
              {
                label: 'Service',
                value:
                  services.find((s) => s.id === previewReq.serviceId)?.slug ?? previewReq.serviceId,
              },
              {
                label: 'Area Scope',
                value: previewReq.payload.areaId
                  ? (areas.find((a) => a.id === previewReq.payload.areaId)?.name ??
                    previewReq.payload.areaId)
                  : 'All Areas (Service Default)',
              },
              { label: 'Visiting Fee', value: formatPaise(previewReq.payload.visitingFeePaise) },
              {
                label: 'Quote Adjustment / Commissionable',
                value: `${previewReq.payload.visitFeeAdjustableInQuote ? 'Adjusted in quote' : 'Separate'} · ${previewReq.payload.commissionable ? 'Commissionable' : 'Non-commissionable'}`,
              },
              {
                label: 'Effective Window',
                value: `${formatInstant(previewReq.payload.effectiveFrom)} → ${formatInstant(previewReq.payload.effectiveTo)}`,
              },
              {
                label: 'Approval Flow',
                value: previewReq.payload.requiresSecondApprover
                  ? 'Pending Second Super Admin Approval'
                  : 'Immediate Approval',
              },
              { label: 'Change Reason', value: previewReq.payload.changeReason ?? '—' },
            ]}
            onConfirm={() => void handlePublish()}
            onCancel={() => setPreviewReq(null)}
          />
        )}
      </div>

      <div className="qf-panel">
        <h3 style={{ marginTop: 0 }}>Effective-Dated Visiting Fee History ({fees.length})</h3>
        {loading ? (
          <p aria-busy="true">Loading visiting fees…</p>
        ) : fees.length === 0 ? (
          <div className="qf-empty">No visiting fee configurations found.</div>
        ) : (
          <div className="qf-table-wrap">
            <table className="qf-table">
              <thead>
                <tr>
                  <th>Service &amp; Area</th>
                  <th>Fee &amp; Flags</th>
                  <th>Version &amp; Effective Dates</th>
                  <th>Last Updated By &amp; Reason</th>
                  <th>Approval</th>
                </tr>
              </thead>
              <tbody>
                {fees.map((fee) => (
                  <tr key={fee.id}>
                    <td>
                      <strong>{fee.serviceName}</strong>
                      <div className="qf-muted">{fee.areaName}</div>
                    </td>
                    <td>
                      <strong>{formatPaise(fee.visitingFeePaise)}</strong>
                      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 4, marginTop: 4 }}>
                        {fee.placeholderFee && (
                          <span className="qf-badge qf-badge--warning">
                            PLACEHOLDER / TEST MODE
                          </span>
                        )}
                        <span className="qf-badge qf-badge--muted">
                          {fee.commissionable ? 'Commissionable' : 'Non-commissionable'}
                        </span>
                        {fee.visitFeeAdjustableInQuote && (
                          <span className="qf-badge qf-badge--ok">Adjusted in Quote</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <strong>v{fee.version}</strong>
                      <div className="qf-muted">From: {formatInstant(fee.effectiveFrom)}</div>
                      <div className="qf-muted">To: {formatInstant(fee.effectiveTo)}</div>
                    </td>
                    <td>
                      <div>{fee.changedByName}</div>
                      <div className="qf-muted">{fee.changeReason}</div>
                    </td>
                    <td>
                      <span
                        className={
                          fee.approvalStatus === 'APPROVED'
                            ? 'qf-badge qf-badge--ok'
                            : 'qf-badge qf-badge--warning'
                        }
                      >
                        {fee.approvalStatus}
                      </span>
                      {fee.approvalStatus === 'PENDING_SECOND_APPROVAL' && fee.id && (
                        <div style={{ marginTop: 6 }}>
                          <button
                            type="button"
                            className="qf-button qf-button--small"
                            onClick={() => void handleApprove(fee.id!)}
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
