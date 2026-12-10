import { useI18n } from '../../i18n/useI18n';

export function OffersAndJobsPage() {
  const { t } = useI18n();

  return (
    <section className="qf-card" aria-labelledby="offers-heading">
      <h2 id="offers-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
        {t.offersHeading}
      </h2>
      <div className="qf-alert qf-alert--warn">
        <strong>PLACEHOLDER</strong> — {t.offersPlaceholderBody}
      </div>
    </section>
  );
}
