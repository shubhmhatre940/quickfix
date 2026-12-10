import { useI18n } from '../../i18n/useI18n';

export function EarningsDuesPage() {
  const { t } = useI18n();

  return (
    <section className="qf-card" aria-labelledby="earnings-heading">
      <h2 id="earnings-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
        {t.earningsHeading}
      </h2>
      <div className="qf-alert qf-alert--warn">
        <strong>TEST MODE / PLACEHOLDER</strong> — {t.earningsPlaceholderBody}
      </div>
    </section>
  );
}
