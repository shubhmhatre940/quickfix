import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import {
  technicianApi,
  TechnicianApiError,
  type AreaOptionDto,
  type ServiceOptionDto,
  type TechnicianDocumentType,
  type TechnicianSkillInput,
} from '../../api/client';
import type { Locale } from '../../i18n/translations';
import { useI18n } from '../../i18n/useI18n';
import { useLocationTracker } from '../location/useLocationTracker';

const DOCUMENT_TYPES: TechnicianDocumentType[] = [
  'GOVERNMENT_ID',
  'ADDRESS_PROOF',
  'SKILL_CERTIFICATE',
  'PROFILE_PHOTO',
  'OTHER',
];

const SKILL_LEVELS: TechnicianSkillInput['skillLevel'][] = ['APPRENTICE', 'STANDARD', 'SENIOR'];

export function ProfileSkillsPage() {
  const { t, setLocale } = useI18n();
  const { profile, loading, refreshState } = useLocationTracker();

  const [services, setServices] = useState<ServiceOptionDto[]>([]);
  const [areas, setAreas] = useState<AreaOptionDto[]>([]);

  const [displayName, setDisplayName] = useState('');
  const [experienceYears, setExperienceYears] = useState('0');
  const [bio, setBio] = useState('');
  const [preferredLanguage, setPreferredLanguage] = useState<Locale>('en');
  const [spokenLanguages, setSpokenLanguages] = useState('en,hi,mr');
  const [emergencyContactName, setEmergencyContactName] = useState('');
  const [emergencyContactPhone, setEmergencyContactPhone] = useState('');
  const [selectedSkills, setSelectedSkills] = useState<
    Record<string, TechnicianSkillInput['skillLevel']>
  >({});
  const [selectedAreaIds, setSelectedAreaIds] = useState<string[]>([]);

  const [saving, setSaving] = useState(false);
  const [profileMessage, setProfileMessage] = useState<string | null>(null);
  const [profileError, setProfileError] = useState<string | null>(null);

  const [acceptingTerms, setAcceptingTerms] = useState(false);
  const [termsError, setTermsError] = useState<string | null>(null);

  const [docType, setDocType] = useState<TechnicianDocumentType>('GOVERNMENT_ID');
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [uploading, setUploading] = useState(false);
  const [docError, setDocError] = useState<string | null>(null);
  const [docSuccess, setDocSuccess] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    technicianApi
      .getCatalogOptions()
      .then((opts) => {
        if (!active) return;
        setServices(opts.services ?? []);
        setAreas(opts.areas ?? []);
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!profile) return;
    setDisplayName(profile.displayName ?? '');
    setExperienceYears(String(profile.experienceYears ?? 0));
    setBio(profile.bio ?? '');
    if (
      profile.preferredLanguage === 'en' ||
      profile.preferredLanguage === 'hi' ||
      profile.preferredLanguage === 'mr'
    ) {
      setPreferredLanguage(profile.preferredLanguage);
    }
    setSpokenLanguages(profile.spokenLanguages ?? 'en,hi,mr');
    setEmergencyContactName(profile.emergencyContactName ?? '');
    setEmergencyContactPhone(profile.emergencyContactPhone ?? '');

    const nextSkills: Record<string, TechnicianSkillInput['skillLevel']> = {};
    for (const s of profile.skills ?? []) {
      if (s.serviceId) {
        nextSkills[s.serviceId] = s.skillLevel ?? 'STANDARD';
      }
    }
    setSelectedSkills(nextSkills);

    const nextAreas = (profile.serviceAreas ?? [])
      .map((a) => a.serviceAreaId)
      .filter((id): id is string => Boolean(id));
    setSelectedAreaIds(nextAreas);
  }, [profile]);

  const toggleSkill = (serviceId: string) => {
    setSelectedSkills((prev) => {
      const next = { ...prev };
      if (next[serviceId]) {
        delete next[serviceId];
      } else {
        next[serviceId] = 'STANDARD';
      }
      return next;
    });
  };

  const toggleArea = (areaId: string) => {
    setSelectedAreaIds((prev) =>
      prev.includes(areaId) ? prev.filter((id) => id !== areaId) : [...prev, areaId]
    );
  };

  const handleSaveProfile = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setProfileError(null);
    setProfileMessage(null);
    setSaving(true);
    try {
      const skillsPayload: TechnicianSkillInput[] = Object.entries(selectedSkills).map(
        ([serviceId, skillLevel]) => ({ serviceId, skillLevel })
      );
      const areasPayload = selectedAreaIds.map((serviceAreaId, idx) => ({
        serviceAreaId,
        priority: idx + 1,
      }));
      await technicianApi.updateProfile({
        displayName: displayName.trim(),
        experienceYears: Number.parseInt(experienceYears, 10) || 0,
        bio: bio.trim(),
        preferredLanguage,
        spokenLanguages: spokenLanguages.trim(),
        emergencyContactName: emergencyContactName.trim(),
        emergencyContactPhone: emergencyContactPhone.trim(),
        skills: skillsPayload,
        serviceAreas: areasPayload,
      });
      setLocale(preferredLanguage);
      await refreshState();
      setProfileMessage(t.profileSaved);
    } catch (err) {
      setProfileError(
        err instanceof TechnicianApiError ? err.message : 'Unable to save technician profile.'
      );
    } finally {
      setSaving(false);
    }
  };

  const handleAcceptTerms = async () => {
    const version = profile?.requiredAgreementVersion ?? 'v1.0-PLACEHOLDER-TEST-MODE';
    setTermsError(null);
    setAcceptingTerms(true);
    try {
      await technicianApi.acceptTerms({ agreementVersion: version });
      await refreshState();
    } catch (err) {
      setTermsError(
        err instanceof TechnicianApiError ? err.message : 'Unable to record terms acceptance.'
      );
    } finally {
      setAcceptingTerms(false);
    }
  };

  const handleFileChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0] ?? null;
    setSelectedFile(file);
  };

  const handleUploadDocument = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setDocError(null);
    setDocSuccess(null);
    if (!selectedFile) {
      setDocError('Please select a synthetic JPEG, PNG, WEBP, or PDF test file.');
      return;
    }
    setUploading(true);
    try {
      await technicianApi.uploadDocument(docType, selectedFile);
      setSelectedFile(null);
      await refreshState();
      setDocSuccess('Document uploaded to private storage and queued for admin review.');
    } catch (err) {
      setDocError(err instanceof TechnicianApiError ? err.message : 'Document upload failed.');
    } finally {
      setUploading(false);
    }
  };

  const verifiedSkillIds = new Set(
    (profile?.skills ?? []).filter((s) => s.verified).map((s) => s.serviceId)
  );
  const termsAccepted = Boolean(profile?.eligibility?.termsAccepted);

  return (
    <>
      <section className="qf-card" aria-labelledby="profile-heading">
        <h2 id="profile-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
          {t.profileHeading}
        </h2>
        {loading && <p className="qf-muted">{t.loadingLabel}</p>}

        {profileError && (
          <div className="qf-alert" role="alert">
            {profileError}
          </div>
        )}
        {profileMessage && (
          <div className="qf-alert qf-alert--ok" role="status">
            {profileMessage}
          </div>
        )}

        <form onSubmit={handleSaveProfile}>
          <div className="qf-grid-2">
            <div className="qf-field">
              <label htmlFor="prof-name">{t.displayNameLabel}</label>
              <input
                id="prof-name"
                type="text"
                required
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="prof-exp">{t.experienceYearsLabel}</label>
              <input
                id="prof-exp"
                type="number"
                min={0}
                max={60}
                value={experienceYears}
                onChange={(e) => setExperienceYears(e.target.value)}
              />
            </div>
          </div>

          <div className="qf-field">
            <label htmlFor="prof-bio">{t.bioLabel}</label>
            <textarea id="prof-bio" rows={2} value={bio} onChange={(e) => setBio(e.target.value)} />
          </div>

          <div className="qf-grid-2">
            <div className="qf-field">
              <label htmlFor="prof-lang">{t.preferredLanguageLabel}</label>
              <select
                id="prof-lang"
                value={preferredLanguage}
                onChange={(e) => setPreferredLanguage(e.target.value as Locale)}
              >
                <option value="en">English (en)</option>
                <option value="hi">हिंदी (hi)</option>
                <option value="mr">मराठी (mr)</option>
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="prof-spoken">{t.spokenLanguagesLabel}</label>
              <input
                id="prof-spoken"
                type="text"
                value={spokenLanguages}
                onChange={(e) => setSpokenLanguages(e.target.value)}
              />
            </div>
          </div>

          <div className="qf-grid-2">
            <div className="qf-field">
              <label htmlFor="prof-em-name">{t.emergencyNameLabel}</label>
              <input
                id="prof-em-name"
                type="text"
                value={emergencyContactName}
                onChange={(e) => setEmergencyContactName(e.target.value)}
              />
            </div>
            <div className="qf-field">
              <label htmlFor="prof-em-phone">{t.emergencyPhoneLabel}</label>
              <input
                id="prof-em-phone"
                type="tel"
                placeholder="+919800000199"
                value={emergencyContactPhone}
                onChange={(e) => setEmergencyContactPhone(e.target.value)}
              />
            </div>
          </div>

          <h3 style={{ fontSize: '0.95rem', marginBottom: 8 }}>{t.skillsHeading}</h3>
          {services.map((service) => {
            const id = service.serviceId ?? '';
            const checked = Boolean(selectedSkills[id]);
            const isVerified = verifiedSkillIds.has(id);
            return (
              <div key={id} className="qf-check-row">
                <label style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <input type="checkbox" checked={checked} onChange={() => toggleSkill(id)} />
                  <span>{service.nameEn ?? service.slug}</span>
                  {checked && (
                    <span className={isVerified ? 'qf-pill qf-pill--live' : 'qf-pill'}>
                      {isVerified ? t.verifiedBadge : t.pendingBadge}
                    </span>
                  )}
                </label>
                {checked && (
                  <select
                    aria-label={`${service.nameEn ?? service.slug} level`}
                    value={selectedSkills[id] ?? 'STANDARD'}
                    onChange={(e) =>
                      setSelectedSkills((prev) => ({
                        ...prev,
                        [id]: e.target.value as TechnicianSkillInput['skillLevel'],
                      }))
                    }
                  >
                    {SKILL_LEVELS.map((lvl) => (
                      <option key={lvl} value={lvl}>
                        {lvl}
                      </option>
                    ))}
                  </select>
                )}
              </div>
            );
          })}

          <h3 style={{ fontSize: '0.95rem', margin: '16px 0 8px' }}>{t.serviceAreasHeading}</h3>
          {areas.map((area) => {
            const id = area.areaId ?? '';
            return (
              <div key={id} className="qf-check-row">
                <label style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <input
                    type="checkbox"
                    checked={selectedAreaIds.includes(id)}
                    onChange={() => toggleArea(id)}
                  />
                  <span>
                    {area.name} ({area.pincode})
                  </span>
                </label>
              </div>
            );
          })}

          <div className="qf-actions">
            <button type="submit" className="qf-button" disabled={saving}>
              {saving ? t.savingProfile : t.saveProfile}
            </button>
          </div>
        </form>
      </section>

      <section className="qf-card" aria-labelledby="terms-heading">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 8,
            flexWrap: 'wrap',
          }}
        >
          <h2 id="terms-heading" style={{ margin: 0, fontSize: '1.05rem' }}>
            {t.termsHeading}
          </h2>
          {profile?.agreementIsPlaceholder !== false && (
            <span className="qf-pill qf-pill--warn">{t.termsPlaceholderBadge}</span>
          )}
        </div>
        <p className="qf-muted" style={{ marginTop: 8 }}>
          Version: <code>{profile?.requiredAgreementVersion ?? 'v1.0-PLACEHOLDER-TEST-MODE'}</code>
        </p>
        <p>{t.termsBody}</p>

        {termsError && (
          <div className="qf-alert" role="alert">
            {termsError}
          </div>
        )}

        {termsAccepted ? (
          <div className="qf-alert qf-alert--ok" role="status">
            {t.termsAcceptedAt} ({profile?.agreementVersion}) —{' '}
            {profile?.agreementAcceptedAt
              ? new Date(profile.agreementAcceptedAt).toLocaleString()
              : ''}
          </div>
        ) : (
          <button
            type="button"
            className="qf-button qf-button--auto"
            disabled={acceptingTerms}
            onClick={() => void handleAcceptTerms()}
          >
            {t.acceptTermsButton}
          </button>
        )}
      </section>

      <section className="qf-card" aria-labelledby="docs-heading">
        <h2 id="docs-heading" style={{ marginTop: 0, fontSize: '1.05rem' }}>
          {t.documentsHeading}
        </h2>
        <div className="qf-alert qf-alert--warn">{t.documentsTestModeHint}</div>

        {docError && (
          <div className="qf-alert" role="alert">
            {docError}
          </div>
        )}
        {docSuccess && (
          <div className="qf-alert qf-alert--ok" role="status">
            {docSuccess}
          </div>
        )}

        <form onSubmit={handleUploadDocument}>
          <div className="qf-grid-2">
            <div className="qf-field">
              <label htmlFor="doc-type">{t.documentTypeLabel}</label>
              <select
                id="doc-type"
                value={docType}
                onChange={(e) => setDocType(e.target.value as TechnicianDocumentType)}
              >
                {DOCUMENT_TYPES.map((dt) => (
                  <option key={dt} value={dt}>
                    {dt.replace(/_/g, ' ')}
                  </option>
                ))}
              </select>
            </div>
            <div className="qf-field">
              <label htmlFor="doc-file">{t.documentFileLabel}</label>
              <input
                id="doc-file"
                type="file"
                accept="image/jpeg,image/png,image/webp,application/pdf"
                onChange={handleFileChange}
              />
            </div>
          </div>
          <button type="submit" className="qf-button qf-button--auto" disabled={uploading}>
            {uploading ? t.uploadingDocument : t.uploadDocumentButton}
          </button>
        </form>

        <div style={{ marginTop: 16 }}>
          {(profile?.documents ?? []).length === 0 ? (
            <p className="qf-muted">{t.noDocumentsYet}</p>
          ) : (
            <ul className="qf-list">
              {(profile?.documents ?? []).map((doc) => (
                <li key={doc.id}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                    <strong>
                      {doc.documentType?.replace(/_/g, ' ')} — {doc.originalFilename}
                    </strong>
                    <span
                      className={
                        doc.reviewStatus === 'APPROVED'
                          ? 'qf-pill qf-pill--live'
                          : doc.reviewStatus === 'REJECTED'
                            ? 'qf-pill qf-pill--danger'
                            : 'qf-pill qf-pill--warn'
                      }
                    >
                      {doc.reviewStatus ?? 'PENDING'}
                    </span>
                  </div>
                  <div className="qf-muted">
                    {doc.contentType} · {Math.max(1, Math.round((doc.sizeBytes ?? 0) / 1024))} KB
                    {doc.reviewNote ? ` · Note: ${doc.reviewNote}` : ''}
                  </div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>
    </>
  );
}
