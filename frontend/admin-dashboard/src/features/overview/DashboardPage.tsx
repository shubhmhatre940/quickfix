import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { adminApi, type AdminOverviewResponse } from '../../api/client';

const ACTIVE_PHASE_2_SCREENS = [
  {
    title: 'Service Catalogue',
    to: '/catalogue',
    desc: 'Categories, sub-services, 48 issue types, EN/HI/MR translation review badges, service areas, and WhatsApp bot preview.',
  },
  {
    title: 'Pricing & Visit Fees',
    to: '/pricing',
    desc: 'Effective-dated visiting fees in exact integer paise with optional area overrides and PLACEHOLDER/TEST MODE labels.',
  },
  {
    title: 'Commission & Policies',
    to: '/policies/commission',
    desc: '5-level commission hierarchy (5%–25% bounds), live snapshot resolver, warranty terms, and weekly remittance cycle.',
  },
  {
    title: 'Cancellation Rules',
    to: '/policies/cancellation',
    desc: '4 actor cancellation & no-show rules (fees disabled by default, 15 min wait, manual recording only).',
  },
  {
    title: 'Dispatch Settings',
    to: '/policies/dispatch',
    desc: 'Dense-urban Mumbai waves (0–1, 1–2, 2–3, max 5 km, 15s offer window) and 09:00–21:00 IST operating hours.',
  },
  {
    title: 'Technicians & Presence',
    to: '/technicians',
    desc: 'Technician onboarding, verification approvals (PENDING/APPROVED/REJECTED/SUSPENDED), audited private document downloads, and honest live/stale presence status.',
  },
];

const UPCOMING_MODULES = [
  'Bookings & Quotes (Phases 4–6)',
  'Live Operations Map (Phase 5)',
  'Weekly Commission & Remittances (Phase 7)',
  'Retention & Reports (Phase 8)',
];

export function DashboardPage() {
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
    <>
      {loadError && (
        <div className="qf-alert" role="alert">
          {loadError}
        </div>
      )}

      <section className="qf-grid" aria-label="Platform Status">
        <article className="qf-stat-card">
          <h2 style={{ marginTop: 0, fontSize: '1rem' }}>Platform Phase</h2>
          <p style={{ fontSize: '1.15rem', fontWeight: 700, margin: '4px 0' }}>
            {overview?.phase ?? 'PHASE_2_ADMIN_CONFIG'}
          </p>
          <p className="qf-muted" style={{ margin: 0 }}>
            RBAC, effective-dated versioning, and audit logging enforced server-side.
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

      <section style={{ marginTop: 28 }} aria-labelledby="active-config-heading">
        <h2 id="active-config-heading">Active Operations &amp; Configuration Screens</h2>
        <div className="qf-grid">
          {ACTIVE_PHASE_2_SCREENS.map((item) => (
            <article key={item.to} className="qf-stat-card">
              <h3 style={{ marginTop: 0, fontSize: '1rem' }}>{item.title}</h3>
              <p className="qf-muted">{item.desc}</p>
              <Link className="qf-button qf-button--small" to={item.to}>
                Open {item.title}
              </Link>
            </article>
          ))}
        </div>
      </section>

      <section style={{ marginTop: 28 }} aria-labelledby="upcoming-modules-heading">
        <h2 id="upcoming-modules-heading">Upcoming Operational Modules (Phases 3–8)</h2>
        <div className="qf-grid">
          {UPCOMING_MODULES.map((name) => (
            <div key={name} className="qf-stat-card">
              <strong>{name}</strong>
              <p className="qf-muted" style={{ margin: '6px 0 0' }}>
                PLACEHOLDER — Scheduled for upcoming implementation phase.
              </p>
            </div>
          ))}
        </div>
      </section>
    </>
  );
}
