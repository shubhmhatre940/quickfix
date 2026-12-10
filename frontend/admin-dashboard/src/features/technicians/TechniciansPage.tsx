import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type AdminTechnicianPresenceView,
  type AdminTechnicianSummaryResponse,
  type TechnicianProfileResponse,
  type UpdateTechnicianVerificationRequest,
} from '../../api/client';
import { formatInstant } from '../../utils/format';

function formatMaybeInstant(iso?: string): string {
  return iso ? formatInstant(iso) : '—';
}

type StatusFilter = 'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';

const STATUS_FILTERS: StatusFilter[] = ['ALL', 'PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED'];

function statusBadgeClass(status?: string): string {
  if (status === 'APPROVED') return 'qf-badge qf-badge--ok';
  if (status === 'REJECTED' || status === 'SUSPENDED') return 'qf-badge qf-badge--danger';
  return 'qf-badge qf-badge--warning';
}

function renderPresenceCell(presence?: AdminTechnicianPresenceView) {
  if (!presence || !presence.online) {
    return <span className="qf-badge qf-badge--muted">{presence?.status ?? 'OFFLINE'}</span>;
  }
  if (
    presence.stale ||
    presence.locationState === 'STALE' ||
    presence.status === 'LOCATION_STALE'
  ) {
    return (
      <div>
        <span className="qf-badge qf-badge--danger">STALE (NOT LIVE)</span>
        <div className="qf-muted" style={{ fontSize: '0.78rem' }}>
          Last fix: {formatMaybeInstant(presence.latestLocationAt)}
        </div>
      </div>
    );
  }
  if (presence.locationState === 'DEGRADED') {
    return (
      <div>
        <span className="qf-badge qf-badge--warning">DEGRADED</span>
        <div className="qf-muted" style={{ fontSize: '0.78rem' }}>
          ±{Math.round(presence.latestAccuracyM ?? 0)} m ·{' '}
          {formatMaybeInstant(presence.latestLocationAt)}
        </div>
      </div>
    );
  }
  return (
    <div>
      <span className="qf-badge qf-badge--ok">
        {presence.status} · {presence.locationState}
      </span>
      <div className="qf-muted" style={{ fontSize: '0.78rem' }}>
        ±{Math.round(presence.latestAccuracyM ?? 0)} m ·{' '}
        {formatMaybeInstant(presence.latestLocationAt)}
      </div>
    </div>
  );
}

export function TechniciansPage() {
  const [filter, setFilter] = useState<StatusFilter>('ALL');
  const [technicians, setTechnicians] = useState<AdminTechnicianSummaryResponse[]>([]);
  const [presenceByTech, setPresenceByTech] = useState<Record<string, AdminTechnicianPresenceView>>(
    {}
  );
  const [selectedDetail, setSelectedDetail] = useState<TechnicianProfileResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  // Provision form
  const [showCreate, setShowCreate] = useState(false);
  const [newPhone, setNewPhone] = useState('');
  const [newName, setNewName] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newReason, setNewReason] = useState('');
  const [creating, setCreating] = useState(false);

  // Verification review form
  const [verStatus, setVerStatus] =
    useState<UpdateTechnicianVerificationRequest['verificationStatus']>('APPROVED');
  const [verActive, setVerActive] = useState(true);
  const [verReason, setVerReason] = useState('');
  const [savingVerification, setSavingVerification] = useState(false);

  // Document review notes keyed by document id
  const [docNotes, setDocNotes] = useState<Record<string, string>>({});

  const loadList = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [techList, presenceList] = await Promise.all([
        adminApi.listTechnicians(filter === 'ALL' ? undefined : filter),
        adminApi.listTechnicianPresence().catch(() => [] as AdminTechnicianPresenceView[]),
      ]);
      setTechnicians(techList);
      const map: Record<string, AdminTechnicianPresenceView> = {};
      for (const p of presenceList) {
        if (p.technicianId) map[p.technicianId] = p;
      }
      setPresenceByTech(map);
    } catch (err) {
      setError(formatApiError(err, 'Unable to load technicians list.'));
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    void loadList();
  }, [loadList]);

  const inspectTechnician = async (id: string) => {
    setDetailLoading(true);
    setError(null);
    setSuccess(null);
    try {
      const detail = await adminApi.getTechnician(id);
      setSelectedDetail(detail);
      setVerStatus(detail.verificationStatus ?? 'PENDING');
      setVerActive(Boolean(detail.activeStatus));
      setVerReason('');
    } catch (err) {
      setError(formatApiError(err, 'Unable to load technician details.'));
    } finally {
      setDetailLoading(false);
    }
  };

  const handleCreateTechnician = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    setSuccess(null);
    setCreating(true);
    try {
      const created = await adminApi.createTechnician({
        phoneE164: newPhone.trim(),
        displayName: newName.trim(),
        initialPassword: newPassword,
        reason: newReason.trim(),
      });
      setShowCreate(false);
      setNewPhone('');
      setNewName('');
      setNewPassword('');
      setNewReason('');
      setSuccess(`Provisioned technician ${created.displayName} (${created.phoneE164}).`);
      await loadList();
      if (created.userId) {
        setSelectedDetail(created);
      }
    } catch (err) {
      setError(formatApiError(err, 'Unable to provision technician account.'));
    } finally {
      setCreating(false);
    }
  };

  const handleVerificationSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedDetail?.userId) return;
    setError(null);
    setSuccess(null);
    setSavingVerification(true);
    try {
      const updated = await adminApi.updateTechnicianVerification(selectedDetail.userId, {
        verificationStatus: verStatus,
        activeStatus: verActive,
        reason: verReason.trim(),
      });
      setSelectedDetail(updated);
      setVerReason('');
      setSuccess(
        `Updated verification status for ${updated.displayName} to ${updated.verificationStatus} (audit logged).`
      );
      await loadList();
    } catch (err) {
      setError(formatApiError(err, 'Unable to update verification status.'));
    } finally {
      setSavingVerification(false);
    }
  };

  const handleToggleSkillVerified = async (skillId: string, nextVerified: boolean) => {
    if (!selectedDetail?.userId) return;
    setError(null);
    setSuccess(null);
    try {
      await adminApi.verifyTechnicianSkill(selectedDetail.userId, skillId, {
        verified: nextVerified,
        reason: nextVerified ? 'Admin verified technician skill' : 'Admin revoked skill check',
      });
      await inspectTechnician(selectedDetail.userId);
      await loadList();
      setSuccess('Skill verification updated and audit logged.');
    } catch (err) {
      setError(formatApiError(err, 'Unable to update skill verification.'));
    }
  };

  const handleReviewDocument = async (docId: string, reviewStatus: 'APPROVED' | 'REJECTED') => {
    if (!selectedDetail?.userId) return;
    setError(null);
    setSuccess(null);
    try {
      await adminApi.reviewTechnicianDocument(selectedDetail.userId, docId, {
        reviewStatus,
        reviewNote: (docNotes[docId] ?? '').trim() || `Marked ${reviewStatus} by admin`,
      });
      await inspectTechnician(selectedDetail.userId);
      await loadList();
      setSuccess(`Document marked ${reviewStatus} (audit logged).`);
    } catch (err) {
      setError(formatApiError(err, 'Unable to review document.'));
    }
  };

  const handleDownloadDocument = async (docId: string, filename: string) => {
    if (!selectedDetail?.userId) return;
    setError(null);
    setSuccess(null);
    try {
      const blob = await adminApi.downloadTechnicianDocument(selectedDetail.userId, docId);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = filename || 'document';
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      setSuccess(
        `Downloaded ${filename} — access recorded in audit_logs (ADMIN_DOCUMENT_ACCESSED).`
      );
    } catch (err) {
      setError(formatApiError(err, 'Unable to download private document.'));
    }
  };

  return (
    <>
      <section className="qf-panel" aria-labelledby="tech-page-heading">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 12,
          }}
        >
          <div>
            <h2 id="tech-page-heading" style={{ margin: 0 }}>
              Technician Onboarding, Verification &amp; Presence
            </h2>
            <p className="qf-muted" style={{ margin: '4px 0 0' }}>
              Only <strong>APPROVED</strong> and <strong>ACTIVE</strong> technicians with accepted
              terms may go online. Stale GPS positions are never reported as LIVE.
            </p>
          </div>
          <div className="qf-actions-row" style={{ marginTop: 0 }}>
            <button
              type="button"
              className="qf-button qf-button--secondary"
              onClick={() => void loadList()}
            >
              Refresh
            </button>
            <button
              type="button"
              className="qf-button"
              onClick={() => setShowCreate((prev) => !prev)}
            >
              {showCreate ? 'Hide Provision Form' : 'Provision Technician'}
            </button>
          </div>
        </div>

        <div className="qf-notice" style={{ marginTop: 12 }}>
          <strong>TEST MODE / SYNTHETIC KYC ONLY:</strong> Do not upload or store real personal
          Aadhaar/PAN documents before production go-live. Every admin document download is
          permanently logged in <code>audit_logs</code>.
        </div>

        {error && (
          <div className="qf-alert" role="alert">
            {error}
          </div>
        )}
        {success && (
          <div className="qf-success" role="status">
            {success}
          </div>
        )}

        {showCreate && (
          <form
            onSubmit={handleCreateTechnician}
            className="qf-preview-box"
            style={{ marginBottom: 16 }}
          >
            <h3 style={{ marginTop: 0 }}>Provision New Technician Account (Starts PENDING)</h3>
            <div className="qf-form-grid">
              <div className="qf-field">
                <label htmlFor="new-tech-phone">Phone (E.164)</label>
                <input
                  id="new-tech-phone"
                  type="tel"
                  required
                  placeholder="+919800000105"
                  value={newPhone}
                  onChange={(e) => setNewPhone(e.target.value)}
                />
              </div>
              <div className="qf-field">
                <label htmlFor="new-tech-name">Display Name</label>
                <input
                  id="new-tech-name"
                  type="text"
                  required
                  value={newName}
                  onChange={(e) => setNewName(e.target.value)}
                />
              </div>
              <div className="qf-field">
                <label htmlFor="new-tech-pass">Initial Password (min 8 chars)</label>
                <input
                  id="new-tech-pass"
                  type="password"
                  required
                  minLength={8}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                />
              </div>
              <div className="qf-field">
                <label htmlFor="new-tech-reason">Audit Reason</label>
                <input
                  id="new-tech-reason"
                  type="text"
                  required
                  minLength={3}
                  placeholder="Pilot technician onboarding"
                  value={newReason}
                  onChange={(e) => setNewReason(e.target.value)}
                />
              </div>
            </div>
            <button type="submit" className="qf-button" disabled={creating}>
              {creating ? 'Provisioning…' : 'Create Technician Account'}
            </button>
          </form>
        )}

        <div className="qf-tabs" role="tablist" aria-label="Filter by verification status">
          {STATUS_FILTERS.map((statusOption) => (
            <button
              key={statusOption}
              type="button"
              role="tab"
              aria-selected={filter === statusOption}
              className={filter === statusOption ? 'qf-tab qf-tab--active' : 'qf-tab'}
              onClick={() => setFilter(statusOption)}
            >
              {statusOption}
            </button>
          ))}
        </div>

        {loading ? (
          <p className="qf-muted">Loading technicians…</p>
        ) : technicians.length === 0 ? (
          <div className="qf-empty">No technicians match the selected verification filter.</div>
        ) : (
          <div className="qf-table-wrap">
            <table className="qf-table">
              <thead>
                <tr>
                  <th>Technician</th>
                  <th>Verification</th>
                  <th>Terms</th>
                  <th>Skills</th>
                  <th>Docs</th>
                  <th>Live Presence / Freshness</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {technicians.map((tech) => {
                  const techId = tech.userId ?? '';
                  return (
                    <tr key={techId}>
                      <td>
                        <strong>{tech.displayName}</strong>
                        <div className="qf-muted">{tech.phoneE164}</div>
                      </td>
                      <td>
                        <span className={statusBadgeClass(tech.verificationStatus)}>
                          {tech.verificationStatus}
                        </span>
                        <div className="qf-muted" style={{ fontSize: '0.78rem' }}>
                          {tech.activeStatus ? 'Active' : 'Inactive'}
                        </div>
                      </td>
                      <td>
                        {tech.termsAcceptedForCurrentVersion ? (
                          <span className="qf-badge qf-badge--ok">Accepted</span>
                        ) : (
                          <span className="qf-badge qf-badge--warning">Pending</span>
                        )}
                      </td>
                      <td>
                        {tech.verifiedSkillCount ?? 0} / {tech.skillCount ?? 0}
                      </td>
                      <td>
                        {tech.documentCount ?? 0} ({tech.pendingDocumentCount ?? 0} pending)
                      </td>
                      <td>{renderPresenceCell(presenceByTech[techId])}</td>
                      <td>
                        <button
                          type="button"
                          className="qf-button qf-button--small"
                          onClick={() => void inspectTechnician(techId)}
                        >
                          Inspect &amp; Review
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {detailLoading && <p className="qf-muted">Loading technician profile…</p>}

      {selectedDetail && (
        <section className="qf-panel" aria-labelledby="tech-detail-heading">
          <h3 id="tech-detail-heading" style={{ marginTop: 0 }}>
            Review Technician: {selectedDetail.displayName} ({selectedDetail.phoneE164})
          </h3>
          <p className="qf-muted">
            Current Status:{' '}
            <span className={statusBadgeClass(selectedDetail.verificationStatus)}>
              {selectedDetail.verificationStatus}
            </span>{' '}
            · Profile completion: <strong>{selectedDetail.profileCompletionPercent ?? 0}%</strong> ·
            Last verified by: <strong>{selectedDetail.verifiedByName ?? '—'}</strong> (
            {formatMaybeInstant(selectedDetail.verifiedAt)})
          </p>

          <form onSubmit={handleVerificationSubmit} style={{ marginBottom: 24 }}>
            <div className="qf-form-grid">
              <div className="qf-field">
                <label htmlFor="ver-status">Verification Decision</label>
                <select
                  id="ver-status"
                  value={verStatus}
                  onChange={(e) =>
                    setVerStatus(
                      e.target.value as UpdateTechnicianVerificationRequest['verificationStatus']
                    )
                  }
                >
                  <option value="PENDING">PENDING</option>
                  <option value="APPROVED">APPROVED</option>
                  <option value="REJECTED">REJECTED</option>
                  <option value="SUSPENDED">SUSPENDED</option>
                </select>
              </div>
              <div className="qf-field">
                <label htmlFor="ver-reason">Mandatory Audit Reason</label>
                <input
                  id="ver-reason"
                  type="text"
                  required
                  minLength={3}
                  placeholder="Reason for approval, rejection, or suspension"
                  value={verReason}
                  onChange={(e) => setVerReason(e.target.value)}
                />
              </div>
            </div>
            <label className="qf-field-inline">
              <input
                type="checkbox"
                checked={verActive}
                onChange={(e) => setVerActive(e.target.checked)}
              />
              <span>Active status enabled (required along with APPROVED to go online)</span>
            </label>
            <button type="submit" className="qf-button" disabled={savingVerification}>
              {savingVerification ? 'Saving…' : 'Save Verification Decision'}
            </button>
          </form>

          <h4>Declared Skills</h4>
          {(selectedDetail.skills ?? []).length === 0 ? (
            <p className="qf-muted">No skills added by technician yet.</p>
          ) : (
            <div className="qf-table-wrap" style={{ marginBottom: 20 }}>
              <table className="qf-table">
                <thead>
                  <tr>
                    <th>Service</th>
                    <th>Level</th>
                    <th>Status</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {(selectedDetail.skills ?? []).map((skill) => {
                    const skillId = skill.id ?? '';
                    return (
                      <tr key={skillId}>
                        <td>{skill.serviceName}</td>
                        <td>{skill.skillLevel}</td>
                        <td>
                          {skill.verified ? (
                            <span className="qf-badge qf-badge--ok">Verified</span>
                          ) : (
                            <span className="qf-badge qf-badge--warning">Unverified</span>
                          )}
                        </td>
                        <td>
                          <button
                            type="button"
                            className="qf-button qf-button--small qf-button--secondary"
                            onClick={() => void handleToggleSkillVerified(skillId, !skill.verified)}
                          >
                            {skill.verified ? 'Mark Unverified' : 'Verify Skill'}
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          <h4>Private Verification Documents (Audit Logged Access)</h4>
          {(selectedDetail.documents ?? []).length === 0 ? (
            <p className="qf-muted">No documents uploaded yet.</p>
          ) : (
            <div className="qf-table-wrap">
              <table className="qf-table">
                <thead>
                  <tr>
                    <th>Type &amp; File</th>
                    <th>Review Status</th>
                    <th>Review Note</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {(selectedDetail.documents ?? []).map((doc) => {
                    const docId = doc.id ?? '';
                    const fname = doc.originalFilename ?? 'document';
                    return (
                      <tr key={docId}>
                        <td>
                          <strong>{doc.documentType}</strong>
                          <div className="qf-muted">
                            {fname} ({Math.max(1, Math.round((doc.sizeBytes ?? 0) / 1024))} KB)
                          </div>
                        </td>
                        <td>
                          <span className={statusBadgeClass(doc.reviewStatus)}>
                            {doc.reviewStatus}
                          </span>
                        </td>
                        <td>
                          <input
                            aria-label={`Review note for ${fname}`}
                            type="text"
                            placeholder={doc.reviewNote ?? 'Optional review note'}
                            value={docNotes[docId] ?? ''}
                            onChange={(e) =>
                              setDocNotes((prev) => ({ ...prev, [docId]: e.target.value }))
                            }
                          />
                        </td>
                        <td>
                          <div className="qf-actions-row" style={{ marginTop: 0 }}>
                            <button
                              type="button"
                              className="qf-button qf-button--small qf-button--secondary"
                              onClick={() => void handleDownloadDocument(docId, fname)}
                            >
                              Download (Audited)
                            </button>
                            <button
                              type="button"
                              className="qf-button qf-button--small"
                              onClick={() => void handleReviewDocument(docId, 'APPROVED')}
                            >
                              Approve Doc
                            </button>
                            <button
                              type="button"
                              className="qf-button qf-button--small qf-button--secondary"
                              onClick={() => void handleReviewDocument(docId, 'REJECTED')}
                            >
                              Reject Doc
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      )}
    </>
  );
}
