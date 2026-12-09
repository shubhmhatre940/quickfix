import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  adminApi,
  formatApiError,
  type BotCataloguePageDto,
  type CategoryResponse,
  type CreateServiceRequest,
  type LocalisedLabelResponse,
  type ServiceAreaResponse,
  type ServiceResponse,
} from '../../api/client';
import { PublishPreviewBox } from '../../components/PublishPreviewBox';
import { formatInstant } from '../../utils/format';

type CatalogueTab = 'services' | 'categories' | 'areas' | 'bot-preview';

export function CataloguePage() {
  const [tab, setTab] = useState<CatalogueTab>('services');
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [areas, setAreas] = useState<ServiceAreaResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  // Create service form state
  const [categoryId, setCategoryId] = useState('');
  const [slug, setSlug] = useState('');
  const [displayOrder, setDisplayOrder] = useState('1');
  const [requiredSkill, setRequiredSkill] = useState('ELECTRICIAN');
  const [quotePolicy, setQuotePolicy] = useState('INSPECTION_THEN_QUOTE');
  const [labelEn, setLabelEn] = useState('');
  const [labelHi, setLabelHi] = useState('');
  const [labelMr, setLabelMr] = useState('');
  const [changeReason, setChangeReason] = useState('');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [pendingPayload, setPendingPayload] = useState<CreateServiceRequest | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // Bot preview state
  const [botLang, setBotLang] = useState<'en' | 'hi' | 'mr'>('en');
  const [botData, setBotData] = useState<BotCataloguePageDto | null>(null);
  const [botLoading, setBotLoading] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const [cats, svcs, areaList] = await Promise.all([
        adminApi.listCategories(),
        adminApi.listServices(),
        adminApi.listAreas(),
      ]);
      setCategories(cats);
      setServices(svcs);
      setAreas(areaList);
      const firstCat = cats[0];
      if (firstCat?.id && !categoryId) {
        setCategoryId(firstCat.id);
      }
    } catch (err) {
      setLoadError(formatApiError(err, 'Unable to load service catalogue.'));
    } finally {
      setLoading(false);
    }
  }, [categoryId]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const loadBotPreview = useCallback(async (lang: 'en' | 'hi' | 'mr') => {
    setBotLoading(true);
    try {
      const result = await adminApi.getActiveBotCatalogue(lang, 0, 10);
      setBotData(result);
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to load WhatsApp bot catalogue preview.'));
    } finally {
      setBotLoading(false);
    }
  }, []);

  useEffect(() => {
    if (tab === 'bot-preview') {
      void loadBotPreview(botLang);
    }
  }, [tab, botLang, loadBotPreview]);

  const handleMarkReviewed = async (label: LocalisedLabelResponse) => {
    if (!label.id) return;
    setActionError(null);
    setActionSuccess(null);
    try {
      await adminApi.updateTranslationReview(label.id, {
        reviewStatus: 'REVIEWED',
        changeReason: `Native translation verified for ${label.languageCode} label`,
      });
      setActionSuccess(
        `Marked "${label.labelText}" (${label.languageCode}) as REVIEWED and invalidated bot cache.`
      );
      await loadAll();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to update translation review status.'));
    }
  };

  const handleDeactivateService = async (service: ServiceResponse) => {
    if (!service.id) return;
    setActionError(null);
    setActionSuccess(null);
    try {
      const result = await adminApi.deactivateService(
        service.id,
        'Deactivated via Admin Catalogue dashboard'
      );
      setActionSuccess(result.message ?? `Service ${service.slug} deactivated.`);
      await loadAll();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to deactivate service.'));
    }
  };

  const handlePreparePreview = (event: FormEvent) => {
    event.preventDefault();
    setValidationError(null);
    setActionError(null);

    if (!categoryId) {
      setValidationError('Select a parent service category.');
      return;
    }
    if (!/^[a-z0-9-]+$/.test(slug.trim())) {
      setValidationError(
        'Slug must use lowercase letters, numbers, and hyphens only (e.g. elec-ac).'
      );
      return;
    }
    if (!labelEn.trim()) {
      setValidationError('English label is required.');
      return;
    }
    if (changeReason.trim().length < 3) {
      setValidationError('Change reason must be at least 3 characters.');
      return;
    }

    const labels: CreateServiceRequest['labels'] = [
      {
        languageCode: 'en',
        labelText: labelEn.trim(),
        translationReviewStatus: 'REVIEWED',
      },
    ];
    if (labelHi.trim()) {
      labels.push({
        languageCode: 'hi',
        labelText: labelHi.trim(),
        translationReviewStatus: 'NEEDS_REVIEW',
      });
    }
    if (labelMr.trim()) {
      labels.push({
        languageCode: 'mr',
        labelText: labelMr.trim(),
        translationReviewStatus: 'NEEDS_REVIEW',
      });
    }

    setPendingPayload({
      categoryId,
      slug: slug.trim(),
      displayOrder: Math.max(1, Number.parseInt(displayOrder, 10) || 1),
      active: true,
      quotePolicy: quotePolicy.trim(),
      requiredSkill: requiredSkill.trim(),
      labels,
      changeReason: changeReason.trim(),
    });
  };

  const handlePublishService = async () => {
    if (!pendingPayload) return;
    setSubmitting(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      const created = await adminApi.createService(pendingPayload);
      setPendingPayload(null);
      setSlug('');
      setLabelEn('');
      setLabelHi('');
      setLabelMr('');
      setChangeReason('');
      setActionSuccess(
        `Created service "${created.slug}" (v${created.version}) and invalidated bot cache.`
      );
      await loadAll();
    } catch (err) {
      setActionError(formatApiError(err, 'Unable to publish new service.'));
    } finally {
      setSubmitting(false);
    }
  };

  const renderLabels = (labels?: LocalisedLabelResponse[]) => (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
      {(labels ?? []).map((lbl) => (
        <div
          key={lbl.id ?? `${lbl.languageCode}-${lbl.labelText}`}
          style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 6 }}
        >
          <code>{lbl.languageCode}</code>
          <span>{lbl.labelText}</span>
          {lbl.translationReviewStatus === 'NEEDS_REVIEW' ? (
            <>
              <span className="qf-badge qf-badge--warning">NEEDS REVIEW</span>
              <button
                type="button"
                className="qf-button qf-button--secondary qf-button--small"
                onClick={() => void handleMarkReviewed(lbl)}
              >
                Mark Reviewed
              </button>
            </>
          ) : (
            <span className="qf-badge qf-badge--ok">REVIEWED</span>
          )}
        </div>
      ))}
    </div>
  );

  const selectedCategorySlug =
    categories.find((c) => c.id === pendingPayload?.categoryId)?.slug ?? pendingPayload?.categoryId;

  return (
    <section aria-labelledby="catalogue-heading">
      <h2 id="catalogue-heading" style={{ marginTop: 0 }}>
        Service Catalogue &amp; Localisation
      </h2>
      <p className="qf-muted">
        Manage dynamic categories, sub-services, issue types, EN/HI/MR translations, and service
        areas. Hindi and Marathi labels marked <strong>NEEDS REVIEW</strong> remain usable in the
        WhatsApp bot until native speakers confirm them.
      </p>

      <div className="qf-tabs" role="tablist" aria-label="Catalogue sections">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'services'}
          className={tab === 'services' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setTab('services')}
        >
          Services &amp; Issues ({services.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'categories'}
          className={tab === 'categories' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setTab('categories')}
        >
          Categories ({categories.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'areas'}
          className={tab === 'areas' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setTab('areas')}
        >
          Service Areas ({areas.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'bot-preview'}
          className={tab === 'bot-preview' ? 'qf-tab qf-tab--active' : 'qf-tab'}
          onClick={() => setTab('bot-preview')}
        >
          WhatsApp Bot Preview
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

      {loading ? (
        <div className="qf-panel" aria-busy="true">
          Loading service catalogue…
        </div>
      ) : (
        <>
          {tab === 'services' && (
            <>
              <div className="qf-panel">
                <h3 style={{ marginTop: 0 }}>Add New Sub-Service</h3>
                {validationError && (
                  <div className="qf-alert" role="alert">
                    {validationError}
                  </div>
                )}
                <form onSubmit={handlePreparePreview} noValidate>
                  <div className="qf-form-grid">
                    <div className="qf-field">
                      <label htmlFor="svc-category">Category</label>
                      <select
                        id="svc-category"
                        value={categoryId}
                        onChange={(e) => setCategoryId(e.target.value)}
                      >
                        {categories.map((cat) => (
                          <option key={cat.id} value={cat.id}>
                            {cat.slug}
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-slug">Service Slug</label>
                      <input
                        id="svc-slug"
                        value={slug}
                        onChange={(e) => setSlug(e.target.value)}
                        placeholder="e.g. elec-inverter"
                      />
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-order">Display Order</label>
                      <input
                        id="svc-order"
                        type="number"
                        min={1}
                        value={displayOrder}
                        onChange={(e) => setDisplayOrder(e.target.value)}
                      />
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-skill">Required Skill</label>
                      <input
                        id="svc-skill"
                        value={requiredSkill}
                        onChange={(e) => setRequiredSkill(e.target.value)}
                      />
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-quote-policy">Quote Policy</label>
                      <input
                        id="svc-quote-policy"
                        value={quotePolicy}
                        onChange={(e) => setQuotePolicy(e.target.value)}
                      />
                    </div>
                  </div>

                  <div className="qf-form-grid">
                    <div className="qf-field">
                      <label htmlFor="svc-en">English Name (en)</label>
                      <input
                        id="svc-en"
                        value={labelEn}
                        onChange={(e) => setLabelEn(e.target.value)}
                        placeholder="Inverter installation"
                      />
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-hi">Hindi Name (hi — seeded as NEEDS REVIEW)</label>
                      <input
                        id="svc-hi"
                        value={labelHi}
                        onChange={(e) => setLabelHi(e.target.value)}
                        placeholder="इन्व्हर्टर इंस्टॉलेशन"
                      />
                    </div>
                    <div className="qf-field">
                      <label htmlFor="svc-mr">Marathi Name (mr — seeded as NEEDS REVIEW)</label>
                      <input
                        id="svc-mr"
                        value={labelMr}
                        onChange={(e) => setLabelMr(e.target.value)}
                        placeholder="इन्व्हर्टर बसवणे"
                      />
                    </div>
                  </div>

                  <div className="qf-field">
                    <label htmlFor="svc-reason">Change Reason (Required for Audit Log)</label>
                    <input
                      id="svc-reason"
                      value={changeReason}
                      onChange={(e) => setChangeReason(e.target.value)}
                      placeholder="Explain why this service is being added"
                    />
                  </div>

                  <button className="qf-button" type="submit">
                    Preview Before Publishing
                  </button>
                </form>

                {pendingPayload && (
                  <PublishPreviewBox
                    title="Preview New Service"
                    submitting={submitting}
                    summaryRows={[
                      { label: 'Category', value: selectedCategorySlug ?? '—' },
                      { label: 'Slug', value: pendingPayload.slug ?? '—' },
                      { label: 'Required Skill', value: pendingPayload.requiredSkill ?? '—' },
                      {
                        label: 'Labels',
                        value: (pendingPayload.labels ?? [])
                          .map((l) => `${l.languageCode ?? ''}: ${l.labelText ?? ''}`)
                          .join(' | '),
                      },
                      { label: 'Change Reason', value: pendingPayload.changeReason ?? '—' },
                    ]}
                    onConfirm={() => void handlePublishService()}
                    onCancel={() => setPendingPayload(null)}
                  />
                )}
              </div>

              {services.length === 0 ? (
                <div className="qf-empty">No services configured yet.</div>
              ) : (
                <div className="qf-panel">
                  <div className="qf-table-wrap">
                    <table className="qf-table">
                      <thead>
                        <tr>
                          <th>Service &amp; Issues</th>
                          <th>Localised Labels (EN / HI / MR)</th>
                          <th>Version &amp; Metadata</th>
                          <th>Status &amp; Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {services.map((svc) => (
                          <tr key={svc.id}>
                            <td>
                              <strong>{svc.slug}</strong>
                              <div className="qf-muted">
                                Category: <code>{svc.categorySlug}</code> · Skill:{' '}
                                <code>{svc.requiredSkill}</code>
                              </div>
                              <div className="qf-muted">
                                Issue types: <strong>{svc.issues?.length ?? 0}</strong>
                              </div>
                              {svc.referencedByHistory && (
                                <span className="qf-badge qf-badge--muted">History Protected</span>
                              )}
                            </td>
                            <td>{renderLabels(svc.labels)}</td>
                            <td>
                              <div>
                                <strong>v{svc.version}</strong>
                              </div>
                              <div className="qf-muted">Updated by: {svc.updatedByName}</div>
                              <div className="qf-muted">{formatInstant(svc.updatedAt)}</div>
                            </td>
                            <td>
                              <div style={{ marginBottom: 8 }}>
                                <span
                                  className={
                                    svc.active
                                      ? 'qf-badge qf-badge--ok'
                                      : 'qf-badge qf-badge--muted'
                                  }
                                >
                                  {svc.active ? 'ACTIVE' : 'DEACTIVATED'}
                                </span>
                              </div>
                              {svc.active && (
                                <button
                                  type="button"
                                  className="qf-button qf-button--secondary qf-button--small"
                                  onClick={() => void handleDeactivateService(svc)}
                                >
                                  Deactivate
                                </button>
                              )}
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

          {tab === 'categories' && (
            <div className="qf-panel">
              {categories.length === 0 ? (
                <div className="qf-empty">No service categories found.</div>
              ) : (
                <div className="qf-table-wrap">
                  <table className="qf-table">
                    <thead>
                      <tr>
                        <th>Category</th>
                        <th>Localised Labels (EN / HI / MR)</th>
                        <th>Version &amp; Updated By</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {categories.map((cat) => (
                        <tr key={cat.id}>
                          <td>
                            <strong>{cat.slug}</strong>
                            <div className="qf-muted">
                              Order #{cat.displayOrder} · {cat.serviceCount ?? 0} sub-services
                            </div>
                          </td>
                          <td>{renderLabels(cat.labels)}</td>
                          <td>
                            <strong>v{cat.version}</strong>
                            <div className="qf-muted">{cat.updatedByName}</div>
                            <div className="qf-muted">{formatInstant(cat.updatedAt)}</div>
                          </td>
                          <td>
                            <span
                              className={
                                cat.active ? 'qf-badge qf-badge--ok' : 'qf-badge qf-badge--muted'
                              }
                            >
                              {cat.active ? 'ACTIVE' : 'DEACTIVATED'}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {tab === 'areas' && (
            <div className="qf-panel">
              {areas.length === 0 ? (
                <div className="qf-empty">No service areas configured.</div>
              ) : (
                <div className="qf-table-wrap">
                  <table className="qf-table">
                    <thead>
                      <tr>
                        <th>Area</th>
                        <th>Pincode &amp; Timezone</th>
                        <th>PostGIS Centroid</th>
                        <th>Version &amp; Updated By</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {areas.map((area) => (
                        <tr key={area.id}>
                          <td>
                            <strong>{area.name}</strong>
                            <div className="qf-muted">
                              {area.city}, {area.state} (<code>{area.code}</code>)
                            </div>
                          </td>
                          <td>
                            <strong>{area.pincode}</strong>
                            <div className="qf-muted">{area.timezone}</div>
                          </td>
                          <td>
                            {area.centroidLat != null && area.centroidLng != null
                              ? `${area.centroidLat.toFixed(4)}, ${area.centroidLng.toFixed(4)}`
                              : 'Not set'}
                          </td>
                          <td>
                            <strong>v{area.version}</strong>
                            <div className="qf-muted">{area.updatedByName}</div>
                            <div className="qf-muted">{formatInstant(area.updatedAt)}</div>
                          </td>
                          <td>
                            <span
                              className={
                                area.active ? 'qf-badge qf-badge--ok' : 'qf-badge qf-badge--muted'
                              }
                            >
                              {area.active ? 'ACTIVE' : 'INACTIVE'}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {tab === 'bot-preview' && (
            <div className="qf-panel">
              <div
                style={{
                  display: 'flex',
                  flexWrap: 'wrap',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: 12,
                  marginBottom: 16,
                }}
              >
                <div>
                  <h3 style={{ margin: 0 }}>WhatsApp Bot Active Menu Preview</h3>
                  <p className="qf-muted" style={{ margin: '4px 0 0' }}>
                    Live response from <code>GET /api/public/catalog/active</code> (cached with
                    instant invalidation on admin edits).
                  </p>
                </div>
                <div className="qf-field" style={{ marginBottom: 0 }}>
                  <label htmlFor="bot-lang">Bot Language</label>
                  <select
                    id="bot-lang"
                    value={botLang}
                    onChange={(e) => setBotLang(e.target.value as 'en' | 'hi' | 'mr')}
                  >
                    <option value="en">English (en)</option>
                    <option value="hi">Hindi (hi)</option>
                    <option value="mr">Marathi (mr)</option>
                  </select>
                </div>
              </div>

              {botLoading ? (
                <p aria-busy="true">Loading bot menu preview…</p>
              ) : !botData || (botData.categories?.length ?? 0) === 0 ? (
                <div className="qf-empty">No active categories returned by bot catalogue API.</div>
              ) : (
                <>
                  <p className="qf-muted">
                    Cache version: <strong>#{botData.cacheVersion}</strong> · Active categories:{' '}
                    <strong>{botData.totalCategories}</strong>
                  </p>
                  <div className="qf-grid">
                    {botData.categories?.map((cat) => (
                      <article key={cat.id} className="qf-stat-card">
                        <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                          <strong>{cat.label}</strong>
                          {cat.translationReviewStatus === 'NEEDS_REVIEW' && (
                            <span className="qf-badge qf-badge--warning">NEEDS REVIEW</span>
                          )}
                        </div>
                        <ul style={{ paddingLeft: 18, marginBottom: 0 }}>
                          {(cat.services ?? []).map((s) => (
                            <li key={s.id}>
                              {s.label} ({s.issues?.length ?? 0} issues)
                            </li>
                          ))}
                        </ul>
                      </article>
                    ))}
                  </div>
                </>
              )}
            </div>
          )}
        </>
      )}
    </section>
  );
}
