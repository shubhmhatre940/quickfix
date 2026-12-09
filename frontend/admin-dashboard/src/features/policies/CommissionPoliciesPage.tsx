import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type CategoryResponse,
  type CommissionRuleResponse,
  type CreateCommissionRuleRequest,
  type CreateWarrantyPolicyRequest,
  type CreateWeeklyRemittancePolicyRequest,
  type ResolvedCommercialSnapshot,
  type ServiceAreaResponse,
  type ServiceResponse,
  type WarrantyPolicyView,
  type WeeklyRemittancePolicyView,
} from '../../api/client';
import { PublishPreviewBox } from '../../components/PublishPreviewBox';
import {
  defaultEffectiveFromLocal,
  formatBps,
  formatInstant,
  formatPaise,
  localDateTimeToIso,
} from '../../utils/format';

type PolicySubTab = 'commission' | 'resolver' | 'warranty' | 'remittance';
type DayOfWeek = CreateWeeklyRemittancePolicyRequest['cutoffDay'];

const DAYS_OF_WEEK: DayOfWeek[] = [
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
  'SUNDAY',
];

export function CommissionPoliciesPage() {
  const [subTab, setSubTab] = useState<PolicySubTab>('commission');
  const [rules, setRules] = useState<CommissionRuleResponse[]>([]);
  const [warranties, setWarranties] = useState<WarrantyPolicyView[]>([]);
  const [remittances, setRemittances] = useState<WeeklyRemittancePolicyView[]>([]);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [areas, setAreas] = useState<ServiceAreaResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  // Commission rule form state
  const [scopeType, setScopeType] = useState<CreateCommissionRuleRequest['scopeType']>('GLOBAL');
  const [scopeCategoryId, setScopeCategoryId] = useState('');
  const [scopeServiceId, setScopeServiceId] = useState('');
  const [scopeTechnicianId, setScopeTechnicianId] = useState('');
  const [ratePercent, setRatePercent] = useState('12');
  const [repeatRatePercent, setRepeatRatePercent] = useState('');
  const [includeVisitFeeInBase, setIncludeVisitFeeInBase] = useState(false);
  const [includeMaterialsInBase, setIncludeMaterialsInBase] = useState(false);
  const [effectiveFrom, setEffectiveFrom] = useState(defaultEffectiveFromLocal);
  const [effectiveTo, setEffectiveTo] = useState('');
  const [requiresSecondApprover, setRequiresSecondApprover] = useState(false);
  const [changeReason, setChangeReason] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [previewCommission, setPreviewCommission] = useState<CreateCommissionRuleRequest | null>(
    null
  );
  const [submitting, setSubmitting] = useState(false);

  // Live resolver simulator
  const [simServiceId, setSimServiceId] = useState('');
  const [simAreaId, setSimAreaId] = useState('');
  const [simTechId, setSimTechId] = useState('');
  const [simRepeat, setSimRepeat] = useState(false);
  const [simAtTime, setSimAtTime] = useState(defaultEffectiveFromLocal);
  const [simResult, setSimResult] = useState<ResolvedCommercialSnapshot | null>(null);
  const [simLoading, setSimLoading] = useState(false);

  // Warranty form state
  const [warDays, setWarDays] = useState('7');
  const [warClaimDays, setWarClaimDays] = useState('7');
  const [warScope, setWarScope] = useState(
    'PLACEHOLDER (TEST MODE — PENDING LAWYER REVIEW): 7-day workmanship warranty covering approved QuickFix labour.'
  );
  const [warExclusions, setWarExclusions] = useState(
    'PLACEHOLDER (TEST MODE — PENDING LAWYER REVIEW): Excludes customer-supplied materials and unapproved off-platform work.'
  );
  const [warPlaceholder, setWarPlaceholder] = useState(true);
  const [warFrom, setWarFrom] = useState(defaultEffectiveFromLocal);
  const [warReason, setWarReason] = useState('');
  const [previewWarranty, setPreviewWarranty] = useState<CreateWarrantyPolicyRequest | null>(null);

  // Remittance form state
  const [cutoffDay, setCutoffDay] = useState<DayOfWeek>('SUNDAY');
  const [statementDay, setStatementDay] = useState<DayOfWeek>('MONDAY');
  const [dueDay, setDueDay] = useState<DayOfWeek>('WEDNESDAY');
  const [graceDays, setGraceDays] = useState('3');
  const [requireAdminReview, setRequireAdminReview] = useState(true);
  const [excludeDisputed, setExcludeDisputed] = useState(true);
  const [upiPlaceholder, setUpiPlaceholder] = useState('PLACEHOLDER-TEST-MODE@quickfix');
  const [bankNote, setBankNote] = useState(
    'PLACEHOLDER (TEST MODE): Official QuickFix business bank account and UPI ID are NOT YET AVAILABLE (docs/go-live-blockers.md GB-01).'
  );
  const [remPlaceholder, setRemPlaceholder] = useState(true);
  const [remFrom, setRemFrom] = useState(defaultEffectiveFromLocal);
  const [remReason, setRemReason] = useState('');
  const [previewRemittance, setPreviewRemittance] =
    useState<CreateWeeklyRemittancePolicyRequest | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const [commRows, warRows, remRows, catRows, svcRows, areaRows] = await Promise.all([
        adminApi.listCommissionRules(),
        adminApi.listWarrantyPolicies(),
        adminApi.listRemittancePolicies(),
        adminApi.listCategories(),
        adminApi.listServices(),
        adminApi.listAreas(),
      ]);
      setRules(commRows);
      setWarranties(warRows);
      setRemittances(remRows);
      setCategories(catRows);
      setServices(svcRows);
      setAreas(areaRows);
      const firstCat = catRows[0];
      const firstSvc = svcRows[0];
      if (firstCat?.id && !scopeCategoryId) setScopeCategoryId(firstCat.id);
      if (firstSvc?.id && !scopeServiceId) setScopeServiceId(firstSvc.id);
      if (firstSvc?.id && !simServiceId) setSimServiceId(firstSvc.id);
    } catch (err) {
      setLoadError(formatApiError(err, 'Unable to load commercial and operational policies.'));
    } finally {
      setLoading(false);
    }
  }, [scopeCategoryId, scopeServiceId, simServiceId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const activeGlobalRule = rules.find(
    (r) => r.scopeType === 'GLOBAL' && r.approvalStatus === 'APPROVED'
  );
  const minAllowedBps = activeGlobalRule?.minAllowedBps ?? 500;
  const maxAllowedBps = activeGlobalRule?.maxAllowedBps ?? 2500;

  const handlePrepareCommission = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    setActionError(null);

    const rateNum = Number.parseFloat(ratePercent);
    if (Number.isNaN(rateNum)) {
      setValidationError('Enter a valid commission percentage.');
      return;
    }
    const rateBps = Math.round(rateNum * 100);
    if (rateBps < minAllowedBps || rateBps > maxAllowedBps) {
      setValidationError(
        `Commission rate ${formatBps(rateBps)} is outside the configured allowed range ${formatBps(minAllowedBps)} to ${formatBps(maxAllowedBps)}.`
      );
      return;
    }

    let repeatRateBps: number | undefined;
    if (repeatRatePercent.trim()) {
      const repNum = Number.parseFloat(repeatRatePercent);
      if (Number.isNaN(repNum)) {
        setValidationError('Enter a valid repeat-booking commission percentage.');
        return;
      }
      repeatRateBps = Math.round(repNum * 100);
      if (repeatRateBps < minAllowedBps || repeatRateBps > maxAllowedBps) {
        setValidationError(
          `Repeat rate ${formatBps(repeatRateBps)} is outside the configured allowed range ${formatBps(minAllowedBps)} to ${formatBps(maxAllowedBps)}.`
        );
        return;
      }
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
    if (
      (scopeType === 'TECHNICIAN' || scopeType === 'TECHNICIAN_SERVICE') &&
      !scopeTechnicianId.trim()
    ) {
      setValidationError('Enter the technician UUID for technician-scoped overrides.');
      return;
    }

    setPreviewCommission({
      scopeType,
      scopeCategoryId: scopeType === 'CATEGORY' ? scopeCategoryId : undefined,
      scopeServiceId:
        scopeType === 'SERVICE' || scopeType === 'TECHNICIAN_SERVICE' ? scopeServiceId : undefined,
      scopeTechnicianId:
        scopeType === 'TECHNICIAN' || scopeType === 'TECHNICIAN_SERVICE'
          ? scopeTechnicianId.trim()
          : undefined,
      rateBps,
      minAllowedBps: scopeType === 'GLOBAL' ? minAllowedBps : undefined,
      maxAllowedBps: scopeType === 'GLOBAL' ? maxAllowedBps : undefined,
      repeatRateBps,
      includeVisitFeeInBase,
      includeMaterialsInBase,
      effectiveFrom: fromIso,
      effectiveTo: toIso,
      requiresSecondApprover,
      changeReason: changeReason.trim(),
    });
  };

  const handlePublishCommission = async () => {
    if (!previewCommission) return;
    setSubmitting(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      const created = await adminApi.createCommissionRule(previewCommission);
      setPreviewCommission(null);
      setChangeReason('');
      setActionSuccess(
        `Published ${created.scopeType} commission rule v${created.version} (${formatBps(created.rateBps)}) — status: ${created.approvalStatus}.`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish commission rule.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleApproveCommission = async (id: string) => {
    setActionError(null);
    setActionSuccess(null);
    try {
      const approved = await adminApi.approveCommissionRule(id, {
        approvalNote: 'Second Super Admin approval via Admin Dashboard',
      });
      setActionSuccess(`Approved commission rule v${approved.version} (${approved.scopeType}).`);
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to approve commission rule.'));
    }
  };

  const handleRunSimulator = async (event: FormEvent) => {
    event.preventDefault();
    if (!simServiceId) return;
    setSimLoading(true);
    setActionError(null);
    try {
      const snap = await adminApi.resolveCommercialPreview({
        serviceId: simServiceId,
        areaId: simAreaId || undefined,
        technicianId: simTechId.trim() || undefined,
        repeatBooking: simRepeat,
        atTime: localDateTimeToIso(simAtTime),
      });
      setSimResult(snap);
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to resolve commercial snapshot.'));
    } finally {
      setSimLoading(false);
    }
  };

  const handlePrepareWarranty = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    const fromIso = localDateTimeToIso(warFrom);
    if (!fromIso || warReason.trim().length < 3) {
      setValidationError(
        'Provide a valid effective-from timestamp and change reason (>= 3 chars).'
      );
      return;
    }
    setPreviewWarranty({
      durationDays: Number.parseInt(warDays, 10) || 0,
      claimWindowDays: Number.parseInt(warClaimDays, 10) || 0,
      coveredScope: warScope.trim(),
      exclusions: warExclusions.trim(),
      placeholderText: warPlaceholder,
      effectiveFrom: fromIso,
      requiresSecondApprover: false,
      changeReason: warReason.trim(),
    });
  };

  const handlePublishWarranty = async () => {
    if (!previewWarranty) return;
    setSubmitting(true);
    setActionError(null);
    try {
      const created = await adminApi.createWarrantyPolicy(previewWarranty);
      setPreviewWarranty(null);
      setWarReason('');
      setActionSuccess(
        `Published warranty policy v${created.version} (${created.durationDays} days).`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish warranty policy.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handlePrepareRemittance = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    const fromIso = localDateTimeToIso(remFrom);
    if (!fromIso || remReason.trim().length < 3) {
      setValidationError(
        'Provide a valid effective-from timestamp and change reason (>= 3 chars).'
      );
      return;
    }
    setPreviewRemittance({
      cutoffDay,
      statementDay,
      dueDay,
      gracePeriodDays: Number.parseInt(graceDays, 10) || 0,
      requireAdminReviewBeforePause: requireAdminReview,
      excludeDisputedFromPause: excludeDisputed,
      officialUpiIdPlaceholder: upiPlaceholder.trim(),
      officialBankNote: bankNote.trim(),
      placeholder: remPlaceholder,
      effectiveFrom: fromIso,
      requiresSecondApprover: false,
      changeReason: remReason.trim(),
    });
  };

  const handlePublishRemittance = async () => {
    if (!previewRemittance) return;
    setSubmitting(true);
    setActionError(null);
    try {
      const created = await adminApi.createRemittancePolicy(previewRemittance);
      setPreviewRemittance(null);
      setRemReason('');
      setActionSuccess(
        `Published weekly remittance policy v${created.version} (${created.cutoffDay}/${created.statementDay}/${created.dueDay}).`
      );
      await loadData();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish weekly remittance policy.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section aria-labelledby="commission-heading">
      <h2 id="commission-heading" style={{ marginTop: 0 }}>
        Commission Rules, Warranty &amp; Weekly Remittance Policies
      </h2>
      <p className="qf-muted">
        Precedence order:{' '}
        <code>Technician + Service → Technician → Service → Category → Global</code>. All policy
        rows are append-only effective-dated and never alter historical booking snapshots. Allowed
        range configured by active Global rule:{' '}
        <strong>
          {formatBps(minAllowedBps)} to {formatBps(maxAllowedBps)}
        </strong>
        .
      </p>

      <div className="qf-tabs" role="tablist" aria-label="Policy tabs">
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'commission'}
          className={subTab === 'commission' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setSubTab('commission')}
        >
          Commission Rules ({rules.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'resolver'}
          className={subTab === 'resolver' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setSubTab('resolver')}
        >
          Live Snapshot Resolver
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'warranty'}
          className={subTab === 'warranty' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setSubTab('warranty')}
        >
          Warranty Policy ({warranties.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'remittance'}
          className={subTab === 'remittance' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setSubTab('remittance')}
        >
          Weekly Remittance ({remittances.length})
        </button>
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
      {validationError && (
        <div className="qf-alert" role="alert">
          {validationError}
        </div>
      )}

      {loading ? (
        <div className="qf-panel" aria-busy="true">
          Loading policy configurations…
        </div>
      ) : (
        <>
          {subTab === 'commission' && (
            <>
              <div className="qf-panel">
                <h3 style={{ marginTop: 0 }}>Create New Commission Rule Version (Super Admin)</h3>
                <form onSubmit={handlePrepareCommission} noValidate>
                  <div className="qf-form-grid">
                    <div className="qf-field">
                      <label htmlFor="comm-scope">Scope</label>
                      <select
                        id="comm-scope"
                        value={scopeType}
                        onChange={(e) =>
                          setScopeType(e.target.value as CreateCommissionRuleRequest['scopeType'])
                        }
                      >
                        <option value="GLOBAL">GLOBAL</option>
                        <option value="CATEGORY">CATEGORY</option>
                        <option value="SERVICE">SERVICE</option>
                        <option value="TECHNICIAN">TECHNICIAN</option>
                        <option value="TECHNICIAN_SERVICE">TECHNICIAN_SERVICE</option>
                      </select>
                    </div>

                    {scopeType === 'CATEGORY' && (
                      <div className="qf-field">
                        <label htmlFor="comm-cat">Target Category</label>
                        <select
                          id="comm-cat"
                          value={scopeCategoryId}
                          onChange={(e) => setScopeCategoryId(e.target.value)}
                        >
                          {categories.map((c) => (
                            <option key={c.id} value={c.id}>
                              {c.slug}
                            </option>
                          ))}
                        </select>
                      </div>
                    )}

                    {(scopeType === 'SERVICE' || scopeType === 'TECHNICIAN_SERVICE') && (
                      <div className="qf-field">
                        <label htmlFor="comm-svc">Target Service</label>
                        <select
                          id="comm-svc"
                          value={scopeServiceId}
                          onChange={(e) => setScopeServiceId(e.target.value)}
                        >
                          {services.map((s) => (
                            <option key={s.id} value={s.id}>
                              {s.slug}
                            </option>
                          ))}
                        </select>
                      </div>
                    )}

                    {(scopeType === 'TECHNICIAN' || scopeType === 'TECHNICIAN_SERVICE') && (
                      <div className="qf-field">
                        <label htmlFor="comm-tech">Technician User UUID</label>
                        <input
                          id="comm-tech"
                          value={scopeTechnicianId}
                          onChange={(e) => setScopeTechnicianId(e.target.value)}
                          placeholder="UUID of registered technician"
                        />
                      </div>
                    )}

                    <div className="qf-field">
                      <label htmlFor="comm-rate">Commission Rate (%)</label>
                      <input
                        id="comm-rate"
                        type="number"
                        step="0.25"
                        value={ratePercent}
                        onChange={(e) => setRatePercent(e.target.value)}
                      />
                      <span className="qf-muted">
                        Allowed: {(minAllowedBps / 100).toFixed(2)}% –{' '}
                        {(maxAllowedBps / 100).toFixed(2)}%
                      </span>
                    </div>

                    <div className="qf-field">
                      <label htmlFor="comm-repeat">Repeat-Booking Rate (% Optional)</label>
                      <input
                        id="comm-repeat"
                        type="number"
                        step="0.25"
                        value={repeatRatePercent}
                        onChange={(e) => setRepeatRatePercent(e.target.value)}
                        placeholder="Blank = same as standard rate"
                      />
                    </div>

                    <div className="qf-field">
                      <label htmlFor="comm-from">Effective From</label>
                      <input
                        id="comm-from"
                        type="datetime-local"
                        value={effectiveFrom}
                        onChange={(e) => setEffectiveFrom(e.target.value)}
                      />
                    </div>

                    <div className="qf-field">
                      <label htmlFor="comm-to">Effective To (Optional)</label>
                      <input
                        id="comm-to"
                        type="datetime-local"
                        value={effectiveTo}
                        onChange={(e) => setEffectiveTo(e.target.value)}
                      />
                    </div>
                  </div>

                  <div className="qf-form-grid">
                    <label className="qf-field-inline">
                      <input
                        type="checkbox"
                        checked={includeVisitFeeInBase}
                        onChange={(e) => setIncludeVisitFeeInBase(e.target.checked)}
                      />
                      Include visiting fee in commission base (default: false)
                    </label>
                    <label className="qf-field-inline">
                      <input
                        type="checkbox"
                        checked={includeMaterialsInBase}
                        onChange={(e) => setIncludeMaterialsInBase(e.target.checked)}
                      />
                      Include materials in commission base (default: false — labour only)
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
                    <label htmlFor="comm-reason">Change Reason (Mandatory)</label>
                    <input
                      id="comm-reason"
                      value={changeReason}
                      onChange={(e) => setChangeReason(e.target.value)}
                      placeholder="Explain business reason for this commission rule change"
                    />
                  </div>

                  <button className="qf-button" type="submit">
                    Preview Before Publishing
                  </button>
                </form>

                {previewCommission && (
                  <PublishPreviewBox
                    title="Preview Commission Rule Version"
                    submitting={submitting}
                    summaryRows={[
                      { label: 'Scope', value: previewCommission.scopeType },
                      { label: 'Standard Rate', value: formatBps(previewCommission.rateBps) },
                      {
                        label: 'Repeat-Booking Rate',
                        value: previewCommission.repeatRateBps
                          ? formatBps(previewCommission.repeatRateBps)
                          : 'Same as standard rate',
                      },
                      {
                        label: 'Commission Base',
                        value: `Labour${previewCommission.includeVisitFeeInBase ? ' + Visit Fee' : ''}${previewCommission.includeMaterialsInBase ? ' + Materials' : ' (Materials excluded)'}`,
                      },
                      {
                        label: 'Effective Window',
                        value: `${formatInstant(previewCommission.effectiveFrom)} → ${formatInstant(previewCommission.effectiveTo)}`,
                      },
                      { label: 'Change Reason', value: previewCommission.changeReason ?? '—' },
                    ]}
                    onConfirm={() => void handlePublishCommission()}
                    onCancel={() => setPreviewCommission(null)}
                  />
                )}
              </div>

              <div className="qf-panel">
                <h3 style={{ marginTop: 0 }}>Commission Rule History ({rules.length})</h3>
                {rules.length === 0 ? (
                  <div className="qf-empty">No commission rules found.</div>
                ) : (
                  <div className="qf-table-wrap">
                    <table className="qf-table">
                      <thead>
                        <tr>
                          <th>Scope &amp; Target</th>
                          <th>Rate &amp; Base</th>
                          <th>Version &amp; Effective Dates</th>
                          <th>Updated By &amp; Reason</th>
                          <th>Approval</th>
                        </tr>
                      </thead>
                      <tbody>
                        {rules.map((rule) => (
                          <tr key={rule.id}>
                            <td>
                              <strong>{rule.scopeType}</strong>
                              <div className="qf-muted">
                                {rule.scopeCategoryName ??
                                  rule.scopeServiceName ??
                                  rule.scopeTechnicianName ??
                                  'Platform Global Default'}
                              </div>
                            </td>
                            <td>
                              <strong>{formatBps(rule.rateBps)}</strong>
                              <div className="qf-muted">
                                Range: {formatBps(rule.minAllowedBps)} –{' '}
                                {formatBps(rule.maxAllowedBps)}
                              </div>
                              <div className="qf-muted">
                                Repeat:{' '}
                                {rule.repeatRateBps != null
                                  ? formatBps(rule.repeatRateBps)
                                  : 'Default'}
                              </div>
                              <div className="qf-muted">
                                Visit fee in base: {rule.includeVisitFeeInBase ? 'Yes' : 'No'} ·
                                Materials: {rule.includeMaterialsInBase ? 'Yes' : 'Excluded'}
                              </div>
                            </td>
                            <td>
                              <strong>v{rule.version}</strong>
                              <div className="qf-muted">
                                From: {formatInstant(rule.effectiveFrom)}
                              </div>
                              <div className="qf-muted">To: {formatInstant(rule.effectiveTo)}</div>
                            </td>
                            <td>
                              <div>{rule.changedByName}</div>
                              <div className="qf-muted">{rule.changeReason}</div>
                            </td>
                            <td>
                              <span
                                className={
                                  rule.approvalStatus === 'APPROVED'
                                    ? 'qf-badge qf-badge--ok'
                                    : 'qf-badge qf-badge--warning'
                                }
                              >
                                {rule.approvalStatus}
                              </span>
                              {rule.approvalStatus === 'PENDING_SECOND_APPROVAL' && rule.id && (
                                <div style={{ marginTop: 6 }}>
                                  <button
                                    type="button"
                                    className="qf-button qf-button--small"
                                    onClick={() => void handleApproveCommission(rule.id!)}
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
            </>
          )}

          {subTab === 'resolver' && (
            <div className="qf-panel">
              <h3 style={{ marginTop: 0 }}>Live Commercial Snapshot Resolver</h3>
              <p className="qf-muted">
                Simulate the exact commission rule, visiting fee, and 4 actor cancellation policies
                a booking snapshot will lock at any point in time.
              </p>
              <form onSubmit={handleRunSimulator}>
                <div className="qf-form-grid">
                  <div className="qf-field">
                    <label htmlFor="sim-service">Service</label>
                    <select
                      id="sim-service"
                      value={simServiceId}
                      onChange={(e) => setSimServiceId(e.target.value)}
                    >
                      {services.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.slug}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="qf-field">
                    <label htmlFor="sim-area">Area (Optional)</label>
                    <select
                      id="sim-area"
                      value={simAreaId}
                      onChange={(e) => setSimAreaId(e.target.value)}
                    >
                      <option value="">All Areas</option>
                      {areas.map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.name} ({a.pincode})
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="qf-field">
                    <label htmlFor="sim-tech">Technician UUID (Optional)</label>
                    <input
                      id="sim-tech"
                      value={simTechId}
                      onChange={(e) => setSimTechId(e.target.value)}
                    />
                  </div>
                  <div className="qf-field">
                    <label htmlFor="sim-time">Evaluate At Timestamp</label>
                    <input
                      id="sim-time"
                      type="datetime-local"
                      value={simAtTime}
                      onChange={(e) => setSimAtTime(e.target.value)}
                    />
                  </div>
                </div>
                <label className="qf-field-inline">
                  <input
                    type="checkbox"
                    checked={simRepeat}
                    onChange={(e) => setSimRepeat(e.target.checked)}
                  />
                  Repeat customer booking
                </label>
                <button className="qf-button" type="submit" disabled={simLoading}>
                  {simLoading ? 'Resolving…' : 'Resolve Commercial Snapshot'}
                </button>
              </form>

              {simResult && (
                <div className="qf-preview-box">
                  <h4 style={{ marginTop: 0 }}>
                    Resolved Snapshot at {formatInstant(simResult.resolvedAt)}
                  </h4>
                  <dl className="qf-kv-list">
                    <div className="qf-kv-row">
                      <dt>Commission Rule</dt>
                      <dd>
                        {simResult.commission?.scopeType} v{simResult.commission?.version} —{' '}
                        {formatBps(simResult.commission?.effectiveRateBps)}
                      </dd>
                    </div>
                    <div className="qf-kv-row">
                      <dt>Visiting Fee</dt>
                      <dd>
                        v{simResult.visitFee?.version} —{' '}
                        {formatPaise(simResult.visitFee?.visitingFeePaise)}
                      </dd>
                    </div>
                    <div className="qf-kv-row">
                      <dt>Cancellation Policies Resolved</dt>
                      <dd>
                        {Object.keys(simResult.cancellationPolicies ?? {}).length} actor types
                      </dd>
                    </div>
                  </dl>
                </div>
              )}
            </div>
          )}

          {subTab === 'warranty' && (
            <div className="qf-panel">
              <div className="qf-notice" role="status">
                <strong>PLACEHOLDER / TEST MODE (docs/go-live-blockers.md GB-03):</strong> Final
                workmanship warranty terms require CA &amp; lawyer review before pilot launch.
              </div>
              <form onSubmit={handlePrepareWarranty} noValidate>
                <div className="qf-form-grid">
                  <div className="qf-field">
                    <label htmlFor="war-days">Warranty Duration (Days)</label>
                    <input
                      id="war-days"
                      type="number"
                      min={0}
                      max={365}
                      value={warDays}
                      onChange={(e) => setWarDays(e.target.value)}
                    />
                  </div>
                  <div className="qf-field">
                    <label htmlFor="war-claim">Claim Window (Days)</label>
                    <input
                      id="war-claim"
                      type="number"
                      min={0}
                      max={365}
                      value={warClaimDays}
                      onChange={(e) => setWarClaimDays(e.target.value)}
                    />
                  </div>
                  <div className="qf-field">
                    <label htmlFor="war-from">Effective From</label>
                    <input
                      id="war-from"
                      type="datetime-local"
                      value={warFrom}
                      onChange={(e) => setWarFrom(e.target.value)}
                    />
                  </div>
                </div>
                <div className="qf-field">
                  <label htmlFor="war-scope">Covered Scope</label>
                  <textarea
                    id="war-scope"
                    rows={2}
                    value={warScope}
                    onChange={(e) => setWarScope(e.target.value)}
                  />
                </div>
                <div className="qf-field">
                  <label htmlFor="war-exclusions">Exclusions</label>
                  <textarea
                    id="war-exclusions"
                    rows={2}
                    value={warExclusions}
                    onChange={(e) => setWarExclusions(e.target.value)}
                  />
                </div>
                <label className="qf-field-inline">
                  <input
                    type="checkbox"
                    checked={warPlaceholder}
                    onChange={(e) => setWarPlaceholder(e.target.checked)}
                  />
                  Mark text as PLACEHOLDER (pending lawyer review)
                </label>
                <div className="qf-field">
                  <label htmlFor="war-reason">Change Reason (Mandatory)</label>
                  <input
                    id="war-reason"
                    value={warReason}
                    onChange={(e) => setWarReason(e.target.value)}
                  />
                </div>
                <button className="qf-button" type="submit">
                  Preview Warranty Version
                </button>
              </form>

              {previewWarranty && (
                <PublishPreviewBox
                  title="Preview Warranty Policy Version"
                  submitting={submitting}
                  summaryRows={[
                    {
                      label: 'Duration / Claim Window',
                      value: `${previewWarranty.durationDays}d / ${previewWarranty.claimWindowDays}d`,
                    },
                    {
                      label: 'Effective From',
                      value: formatInstant(previewWarranty.effectiveFrom),
                    },
                    { label: 'Change Reason', value: previewWarranty.changeReason ?? '—' },
                  ]}
                  onConfirm={() => void handlePublishWarranty()}
                  onCancel={() => setPreviewWarranty(null)}
                />
              )}

              <div className="qf-table-wrap" style={{ marginTop: 20 }}>
                <table className="qf-table">
                  <thead>
                    <tr>
                      <th>Version &amp; Scope</th>
                      <th>Days</th>
                      <th>Effective &amp; Updated By</th>
                    </tr>
                  </thead>
                  <tbody>
                    {warranties.map((w) => (
                      <tr key={w.id}>
                        <td>
                          <strong>v{w.version}</strong> · {w.serviceName}{' '}
                          {w.placeholderText && (
                            <span className="qf-badge qf-badge--warning">
                              PLACEHOLDER / TEST MODE
                            </span>
                          )}
                          <div className="qf-muted">{w.coveredScope}</div>
                        </td>
                        <td>
                          {w.durationDays}d warranty / {w.claimWindowDays}d claim
                        </td>
                        <td>
                          <div>{w.changedByName}</div>
                          <div className="qf-muted">From: {formatInstant(w.effectiveFrom)}</div>
                          <div className="qf-muted">{w.changeReason}</div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {subTab === 'remittance' && (
            <div className="qf-panel">
              <div className="qf-notice" role="status">
                <strong>PLACEHOLDER / TEST MODE (docs/go-live-blockers.md GB-01):</strong> Official
                QuickFix business bank account and UPI ID are NOT YET AVAILABLE. Never collect real
                remittances until GB-01 is cleared.
              </div>
              <form onSubmit={handlePrepareRemittance} noValidate>
                <div className="qf-form-grid">
                  <div className="qf-field">
                    <label htmlFor="rem-cutoff">Weekly Cut-off Day</label>
                    <select
                      id="rem-cutoff"
                      value={cutoffDay}
                      onChange={(e) => setCutoffDay(e.target.value as DayOfWeek)}
                    >
                      {DAYS_OF_WEEK.map((d) => (
                        <option key={d} value={d}>
                          {d}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="qf-field">
                    <label htmlFor="rem-stmt">Statement Day</label>
                    <select
                      id="rem-stmt"
                      value={statementDay}
                      onChange={(e) => setStatementDay(e.target.value as DayOfWeek)}
                    >
                      {DAYS_OF_WEEK.map((d) => (
                        <option key={d} value={d}>
                          {d}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="qf-field">
                    <label htmlFor="rem-due">Due Day</label>
                    <select
                      id="rem-due"
                      value={dueDay}
                      onChange={(e) => setDueDay(e.target.value as DayOfWeek)}
                    >
                      {DAYS_OF_WEEK.map((d) => (
                        <option key={d} value={d}>
                          {d}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="qf-field">
                    <label htmlFor="rem-grace">Grace Period (Days)</label>
                    <input
                      id="rem-grace"
                      type="number"
                      min={0}
                      max={30}
                      value={graceDays}
                      onChange={(e) => setGraceDays(e.target.value)}
                    />
                  </div>
                  <div className="qf-field">
                    <label htmlFor="rem-upi">Official UPI ID (Placeholder in Test Mode)</label>
                    <input
                      id="rem-upi"
                      value={upiPlaceholder}
                      onChange={(e) => setUpiPlaceholder(e.target.value)}
                    />
                  </div>
                  <div className="qf-field">
                    <label htmlFor="rem-from">Effective From</label>
                    <input
                      id="rem-from"
                      type="datetime-local"
                      value={remFrom}
                      onChange={(e) => setRemFrom(e.target.value)}
                    />
                  </div>
                </div>
                <div className="qf-field">
                  <label htmlFor="rem-bank">Official Bank / Remittance Notice</label>
                  <textarea
                    id="rem-bank"
                    rows={2}
                    value={bankNote}
                    onChange={(e) => setBankNote(e.target.value)}
                  />
                </div>
                <div className="qf-form-grid">
                  <label className="qf-field-inline">
                    <input
                      type="checkbox"
                      checked={requireAdminReview}
                      onChange={(e) => setRequireAdminReview(e.target.checked)}
                    />
                    Require explicit admin review before pausing offers
                  </label>
                  <label className="qf-field-inline">
                    <input
                      type="checkbox"
                      checked={excludeDisputed}
                      onChange={(e) => setExcludeDisputed(e.target.checked)}
                    />
                    Exclude disputed balances from overdue pause
                  </label>
                  <label className="qf-field-inline">
                    <input
                      type="checkbox"
                      checked={remPlaceholder}
                      onChange={(e) => setRemPlaceholder(e.target.checked)}
                    />
                    Mark as PLACEHOLDER / TEST MODE
                  </label>
                </div>
                <div className="qf-field">
                  <label htmlFor="rem-reason">Change Reason (Mandatory)</label>
                  <input
                    id="rem-reason"
                    value={remReason}
                    onChange={(e) => setRemReason(e.target.value)}
                  />
                </div>
                <button className="qf-button" type="submit">
                  Preview Remittance Version
                </button>
              </form>

              {previewRemittance && (
                <PublishPreviewBox
                  title="Preview Weekly Remittance Policy"
                  submitting={submitting}
                  summaryRows={[
                    {
                      label: 'Weekly Cycle',
                      value: `Cut-off ${previewRemittance.cutoffDay} → Statement ${previewRemittance.statementDay} → Due ${previewRemittance.dueDay}`,
                    },
                    { label: 'Grace Period', value: `${previewRemittance.gracePeriodDays} days` },
                    {
                      label: 'Effective From',
                      value: formatInstant(previewRemittance.effectiveFrom),
                    },
                    { label: 'Change Reason', value: previewRemittance.changeReason ?? '—' },
                  ]}
                  onConfirm={() => void handlePublishRemittance()}
                  onCancel={() => setPreviewRemittance(null)}
                />
              )}

              <div className="qf-table-wrap" style={{ marginTop: 20 }}>
                <table className="qf-table">
                  <thead>
                    <tr>
                      <th>Version &amp; Schedule</th>
                      <th>Overdue Guardrails</th>
                      <th>Effective &amp; Updated By</th>
                    </tr>
                  </thead>
                  <tbody>
                    {remittances.map((r) => (
                      <tr key={r.id}>
                        <td>
                          <strong>v{r.version}</strong>{' '}
                          {r.placeholder && (
                            <span className="qf-badge qf-badge--warning">
                              PLACEHOLDER / TEST MODE
                            </span>
                          )}
                          <div className="qf-muted">
                            Cut-off {r.cutoffDay} · Statement {r.statementDay} · Due {r.dueDay} ·{' '}
                            {r.gracePeriodDays}d grace
                          </div>
                        </td>
                        <td>
                          Admin review before pause:{' '}
                          {r.requireAdminReviewBeforePause ? 'Yes' : 'No'}
                          <div className="qf-muted">
                            Disputed excluded: {r.excludeDisputedFromPause ? 'Yes' : 'No'}
                          </div>
                        </td>
                        <td>
                          <div>{r.changedByName}</div>
                          <div className="qf-muted">From: {formatInstant(r.effectiveFrom)}</div>
                          <div className="qf-muted">{r.changeReason}</div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </>
      )}
    </section>
  );
}
