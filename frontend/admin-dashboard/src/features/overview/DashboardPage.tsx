import { useEffect, useState } from 'react';
import { adminApi, type AdminOverviewResponse } from '../../api/client';
import { useAdminAuth } from '../../auth/useAdminAuth';

const PLANNED_MODULES = [
  'Service Catalogue (Phase 2)',
  'Pricing & Visiting Fees (Phase 2)',
  'Commission & Cancellation Policies (Phase 2)',
  'Technician Management (Phase 3)',
  'Live Operations Map (Phase 5)',
  'Bookings & Quotes (Phases 4–6)',
  'Weekly Commission & Remittances (Phase 7)',
  'Audit Logs (Phase 1 API Ready)',
];

export function DashboardPage() {
  const { principal, logout } = useAdminAuth();
  const [overview, setOverview] = useState<AdminOverviewResponse | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    adminApi
      .overview()
      .then((data) => {
        if (active) setOverview(data);
      })
      .catch(() => {
        if (active) setLoadError('Unable to load server overview summary.');
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <main className="qf-layout">
      <header className="qf-topbar">
        <div>
          <h1 style={{ margin: 0 }}>QuickFix Admin Dashboard</h1>
          <p className="qf-muted" style={{ margin: '4px 0 0' }}>
            Signed in as <strong>{principal?.displayName}</strong> · Server-verified role:{' '}
            <code>{principal?.role}</code>
          </p>
        </div>
        <button
          className="qf-button qf-button--secondary"
          type="button"
          onClick={() => void logout()}
        >
          Sign Out
        </button>
      </header>

      {loadError && (
        <div className="qf-alert" role="alert">
          {loadError}
        </div>
      )}

      <section className="qf-grid" aria-label="Foundation Status">
        <article className="qf-stat-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>Foundation Status</h2>
          <p style={{ fontSize: '1.25rem', fontWeight: 700, margin: '4px 0' }}>
            {overview?.phase ?? 'PHASE_1_FOUNDATION'}
          </p>
          <p className="qf-muted" style={{ margin: 0 }}>
            RBAC and audit logging are enforced server-side.
          </p>
        </article>

        <article className="qf-stat-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>Active Admins</h2>
          <p style={{ fontSize: '1.5rem', fontWeight: 700, margin: '4px 0' }}>
            {overview?.activeAdminCount ?? '—'}
          </p>
        </article>

        <article className="qf-stat-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>Active Technicians</h2>
          <p style={{ fontSize: '1.5rem', fontWeight: 700, margin: '4px 0' }}>
            {overview?.activeTechnicianCount ?? '—'}
          </p>
        </article>
      </section>

      <section style={{ marginTop: 28 }} aria-labelledby="planned-modules-heading">
        <h2 id="planned-modules-heading">Placeholder Modules (Coming in Phases 2–8)</h2>
        <div className="qf-grid">
          {PLANNED_MODULES.map((name) => (
            <div key={name} className="qf-stat-card">
              <strong>{name}</strong>
              <p className="qf-muted" style={{ margin: '6px 0 0' }}>
                PLACEHOLDER — Protected foundation shell only.
              </p>
            </div>
          ))}
        </div>
      </section>
    </main>
  );
}
