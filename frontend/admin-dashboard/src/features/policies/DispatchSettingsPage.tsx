import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type CreateDispatchPolicyRequest,
  type DispatchPolicyView,
  type DispatchWaveDto,
} from '../../api/client';
import { PublishPreviewBox } from '../../components/PublishPreviewBox';
import { defaultEffectiveFromLocal, formatInstant, localDateTimeToIso } from '../../utils/format';

export function DispatchSettingsPage() {
  const [policies, setPolicies] = useState<DispatchPolicyView[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  // Form state (seeded Mumbai dense-urban defaults)
  const [waves, setWaves] = useState<DispatchWaveDto[]>([
    { wave: 1, minKm: 0, maxKm: 1 },
    { wave: 2, minKm: 1, maxKm: 2 },
    { wave: 3, minKm: 2, maxKm: 3 },
  ]);
  const [maxRadiusKm, setMaxRadiusKm] = useState('5');
  const [offerWindowSeconds, setOfferWindowSeconds] = useState('15');
  const [batchSize, setBatchSize] = useState('3');
  const [operatingStart, setOperatingStart] = useState('09:00');
  const [operatingEnd, setOperatingEnd] = useState('21:00');
  const [timezone, setTimezone] = useState('Asia/Kolkata');
  const [noTechFallback, setNoTechFallback] = useState('SCHEDULE_OR_WAITLIST');
  const [allowOffersWithoutFreshGps, setAllowOffersWithoutFreshGps] = useState(false);
  const [effectiveFrom, setEffectiveFrom] = useState(defaultEffectiveFromLocal);
  const [effectiveTo, setEffectiveTo] = useState('');
  const [requiresSecondApprover, setRequiresSecondApprover] = useState(false);
  const [changeReason, setChangeReason] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [previewReq, setPreviewReq] = useState<CreateDispatchPolicyRequest | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const rows = await adminApi.listDispatchPolicies();
      setPolicies(rows);
    } catch (err) {
      setLoadError(formatApiError(err, 'Unable to load dispatch policy settings.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const updateWave = (index: number, field: 'minKm' | 'maxKm', value: string) => {
    const parsed = Math.max(0, Number.parseInt(value, 10) || 0);
    setWaves((prev) => prev.map((w, i) => (i === index ? { ...w, [field]: parsed } : w)));
  };

  const addWave = () => {
    setWaves((prev) => {
      const last = prev[prev.length - 1];
      const nextMin = last?.maxKm ?? 0;
      return [...prev, { wave: prev.length + 1, minKm: nextMin, maxKm: nextMin + 1 }];
    });
  };

  const removeLastWave = () => {
    if (waves.length <= 1) return;
    setWaves((prev) => prev.slice(0, -1));
  };

  const handlePreparePreview = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    setActionError(null);

    const maxR = Number.parseInt(maxRadiusKm, 10);
    const windowSec = Number.parseInt(offerWindowSeconds, 10);
    const batch = Number.parseInt(batchSize, 10);
    if (Number.isNaN(maxR) || maxR < 1 || maxR > 50) {
      setValidationError('Max radius must be between 1 and 50 km.');
      return;
    }
    if (Number.isNaN(windowSec) || windowSec < 5 || windowSec > 300) {
      setValidationError('Offer window must be between 5 and 300 seconds.');
      return;
    }
    if (Number.isNaN(batch) || batch < 1 || batch > 20) {
      setValidationError('Batch size must be between 1 and 20 technicians per wave.');
      return;
    }
    for (let i = 0; i < waves.length; i += 1) {
      const curr = waves[i];
      if (!curr) continue;
      const minKm = curr.minKm ?? 0;
      const maxKm = curr.maxKm ?? 0;
      if (maxKm <= minKm) {
        setValidationError(`Wave ${i + 1}: maxKm must be strictly greater than minKm.`);
        return;
      }
      if (maxKm > maxR) {
        setValidationError(`Wave ${i + 1}: maxKm cannot exceed maxRadiusKm (${maxR} km).`);
        return;
      }
      const prevWave = i > 0 ? waves[i - 1] : undefined;
      if (prevWave && minKm < (prevWave.maxKm ?? 0)) {
        setValidationError(`Wave ${i + 1}: minKm overlaps previous wave.`);
        return;
      }
    }
    if (operatingEnd <= operatingStart) {
      setValidationError('Operating end time must be after operating start time.');
      return;
    }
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
    if (changeReason.trim().length < 3) {
      setValidationError('Mandatory change reason must be at least 3 characters.');
      return;
    }

    setPreviewReq({
      waves: waves.map((w, idx) => ({ wave: idx + 1, minKm: w.minKm, maxKm: w.maxKm })),
      maxRadiusKm: maxR,
      offerWindowSeconds: windowSec,
      batchSize: batch,
      operatingStartLocal: operatingStart.length === 5 ? `${operatingStart}:00` : operatingStart,
      operatingEndLocal: operatingEnd.length === 5 ? `${operatingEnd}:00` : operatingEnd,
      timezone: timezone.trim(),
      noTechFallback: noTechFallback.trim(),
      allowOffersWithoutFreshGps,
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
      const created = await adminApi.createDispatchPolicy(previewReq);
      setPreviewReq(null);
      setChangeReason('');
      setActionSuccess(
        `Published dispatch policy v${created.version} (max ${created.maxRadiusKm} km, ${created.offerWindowSeconds}s offer window).`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish dispatch settings.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleApprove = async (id: string) => {
    setActionError(null);
    setActionSuccess(null);
    try {
      const approved = await adminApi.approveDispatchPolicy(id, {
        approvalNote: 'Second Super Admin approval via Admin Dashboard',
      });
      setActionSuccess(`Approved dispatch policy v${approved.version}.`);
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to approve dispatch policy.'));
    }
  };

  return (
    <section aria-labelledby="dispatch-heading">
      <h2 id="dispatch-heading" style={{ marginTop: 0 }}>
        Dispatch &amp; Operating Hours Settings
      </h2>
      <p className="qf-muted">
        Configure dense-urban progressive dispatch radius waves, offer window, batch size, and
        operating hours. Dispatch never starts outside configured operating hours (seeded:
        09:00–21:00 Asia/Kolkata).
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
        <h3 style={{ marginTop: 0 }}>
          Publish New Dispatch Policy Version (Super / Operations Admin)
        </h3>
        {validationError && (
          <div className="qf-alert" role="alert">
            {validationError}
          </div>
        )}
        <form onSubmit={handlePreparePreview} noValidate>
          <div className="qf-form-grid">
            <div className="qf-field">
              <label htmlFor="disp-max-radius">Max Radius (km)</label>
              <input
                id="disp-max-radius"
                type="number"
                min={1}
                max={50}
                value={maxRadiusKm}
                onChange={(e) => setMaxRadiusKm(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-window">Offer Window (Seconds)</label>
              <input
                id="disp-window"
                type="number"
                min={5}
                max={300}
                value={offerWindowSeconds}
                onChange={(e) => setOfferWindowSeconds(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-batch">Batch Size (Techs / Wave)</label>
              <input
                id="disp-batch"
                type="number"
                min={1}
                max={20}
                value={batchSize}
                onChange={(e) => setBatchSize(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-start">Operating Start (Local)</label>
              <input
                id="disp-start"
                type="time"
                value={operatingStart}
                onChange={(e) => setOperatingStart(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-end">Operating End (Local)</label>
              <input
                id="disp-end"
                type="time"
                value={operatingEnd}
                onChange={(e) => setOperatingEnd(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-tz">IANA Timezone</label>
              <input id="disp-tz" value={timezone} onChange={(e) => setTimezone(e.target.value)} />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-fallback">No-Technician Fallback</label>
              <select
                id="disp-fallback"
                value={noTechFallback}
                onChange={(e) => setNoTechFallback(e.target.value)}
              >
                <option value="SCHEDULE_OR_WAITLIST">SCHEDULE_OR_WAITLIST</option>
                <option value="ADMIN_MANUAL_ASSIGN">ADMIN_MANUAL_ASSIGN</option>
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="disp-from">Effective From</label>
              <input
                id="disp-from"
                type="datetime-local"
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="disp-to">Effective To (Optional)</label>
              <input
                id="disp-to"
                type="datetime-local"
                value={effectiveTo}
                onChange={(e) => setEffectiveTo(e.target.value)}
              />
            </div>
          </div>

          <fieldset
            style={{
              border: '1px solid var(--qf-border)',
              borderRadius: 'var(--qf-radius-sm)',
              padding: '12px',
              marginBottom: '16px',
            }}
          >
            <legend style={{ fontWeight: 700, fontSize: '0.875rem' }}>
              Progressive Radius Waves
            </legend>
            {waves.map((wave, idx) => (
              <div key={wave.wave} className="qf-form-grid" style={{ marginBottom: 8 }}>
                <div className="qf-field" style={{ marginBottom: 0 }}>
                  <label htmlFor={`wave-${idx}-min`}>Wave {idx + 1} Min (km)</label>
                  <input
                    id={`wave-${idx}-min`}
                    type="number"
                    min={0}
                    value={wave.minKm}
                    onChange={(e) => updateWave(idx, 'minKm', e.target.value)}
                  />
                </div>
                <div className="qf-field" style={{ marginBottom: 0 }}>
                  <label htmlFor={`wave-${idx}-max`}>Wave {idx + 1} Max (km)</label>
                  <input
                    id={`wave-${idx}-max`}
                    type="number"
                    min={1}
                    value={wave.maxKm}
                    onChange={(e) => updateWave(idx, 'maxKm', e.target.value)}
                  />
                </div>
              </div>
            ))}
            <div className="qf-actions-row">
              <button
                type="button"
                className="qf-button qf-button--secondary qf-button--small"
                onClick={addWave}
              >
                + Add Wave
              </button>
              <button
                type="button"
                className="qf-button qf-button--secondary qf-button--small"
                disabled={waves.length <= 1}
                onClick={removeLastWave}
              >
                Remove Last Wave
              </button>
            </div>
          </fieldset>

          <label className="qf-field-inline">
            <input
              type="checkbox"
              checked={allowOffersWithoutFreshGps}
              onChange={(e) => setAllowOffersWithoutFreshGps(e.target.checked)}
            />
            Allow offers without fresh live GPS (registered base location low-confidence fallback
            only; FD-18 default OFF)
          </label>

          <label className="qf-field-inline">
            <input
              type="checkbox"
              checked={requiresSecondApprover}
              onChange={(e) => setRequiresSecondApprover(e.target.checked)}
            />
            Require second Super Admin approval
          </label>

          <div className="qf-field">
            <label htmlFor="disp-reason">Change Reason (Mandatory)</label>
            <input
              id="disp-reason"
              value={changeReason}
              onChange={(e) => setChangeReason(e.target.value)}
              placeholder="Explain why dispatch parameters are being updated"
            />
          </div>

          <button className="qf-button" type="submit">
            Preview Before Publishing
          </button>
        </form>

        {previewReq && (
          <PublishPreviewBox
            title="Preview Dispatch Policy Version"
            submitting={submitting}
            summaryRows={[
              {
                label: 'Waves',
                value: (previewReq.waves ?? [])
                  .map((w) => `W${w.wave ?? ''}: ${w.minKm ?? 0}–${w.maxKm ?? 0} km`)
                  .join(', '),
              },
              {
                label: 'Max Radius / Window / Batch',
                value: `${previewReq.maxRadiusKm} km · ${previewReq.offerWindowSeconds}s · ${previewReq.batchSize} techs`,
              },
              {
                label: 'Operating Hours',
                value: `${previewReq.operatingStartLocal} – ${previewReq.operatingEndLocal} (${previewReq.timezone})`,
              },
              {
                label: 'Allow Offers Without Fresh GPS',
                value: previewReq.allowOffersWithoutFreshGps
                  ? 'ENABLED (low-confidence base fallback)'
                  : 'DISABLED (fresh live GPS required)',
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
        <h3 style={{ marginTop: 0 }}>Dispatch Policy History ({policies.length})</h3>
        {loading ? (
          <p aria-busy="true">Loading dispatch policies…</p>
        ) : policies.length === 0 ? (
          <div className="qf-empty">No dispatch policies configured.</div>
        ) : (
          <div className="qf-table-wrap">
            <table className="qf-table">
              <thead>
                <tr>
                  <th>Version &amp; Waves</th>
                  <th>Timing &amp; Operating Hours</th>
                  <th>Effective Dates</th>
                  <th>Updated By &amp; Reason</th>
                  <th>Approval</th>
                </tr>
              </thead>
              <tbody>
                {policies.map((pol) => (
                  <tr key={pol.id}>
                    <td>
                      <strong>v{pol.version}</strong>
                      <div className="qf-muted">
                        {(pol.waves ?? [])
                          .map((w) => `W${w.wave}: ${w.minKm}–${w.maxKm} km`)
                          .join(' · ')}
                      </div>
                      <div className="qf-muted">
                        Max radius: {pol.maxRadiusKm} km · Batch: {pol.batchSize}
                      </div>
                    </td>
                    <td>
                      <div>Offer window: {pol.offerWindowSeconds}s</div>
                      <div className="qf-muted">
                        Hours: {String(pol.operatingStartLocal)} – {String(pol.operatingEndLocal)} (
                        {pol.timezone})
                      </div>
                      <div className="qf-muted">Fallback: {pol.noTechFallback}</div>
                      <div className="qf-muted">
                        Stale/No-GPS offers:{' '}
                        {pol.allowOffersWithoutFreshGps ? 'Allowed (low-confidence)' : 'Blocked'}
                      </div>
                    </td>
                    <td>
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
