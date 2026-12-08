import { useTechnicianAuth } from '../../auth/useTechnicianAuth';

export function DashboardPage() {
  const { principal, logout } = useTechnicianAuth();

  return (
    <main className="qf-mobile-shell">
      <section className="qf-card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 12,
          }}
        >
          <div>
            <h1 style={{ margin: 0, fontSize: '1.35rem' }}>Technician Portal</h1>
            <p className="qf-muted" style={{ margin: '4px 0 0' }}>
              {principal?.displayName} · <span className="qf-pill">{principal?.accountStatus}</span>
            </p>
          </div>
          <button
            className="qf-button qf-button--secondary"
            type="button"
            onClick={() => void logout()}
          >
            Sign Out
          </button>
        </div>
      </section>

      <section className="qf-card">
        <h2 style={{ marginTop: 0, fontSize: '1.05rem' }}>
          Availability &amp; Live Location (Phase 3)
        </h2>
        <p className="qf-muted" style={{ margin: 0 }}>
          Status: <strong>OFFLINE (PLACEHOLDER)</strong>. Browser-based consent geolocation runs
          only while this portal is open and permission is granted; no background tracking is
          claimed.
        </p>
      </section>

      <section className="qf-card">
        <h2 style={{ marginTop: 0, fontSize: '1.05rem' }}>Offers, Active Jobs &amp; Weekly Dues</h2>
        <p className="qf-muted" style={{ margin: 0 }}>
          PLACEHOLDER — Protected technician shell verified by backend Phase 1 authentication.
          Feature workflows arrive in Phases 3–7.
        </p>
      </section>
    </main>
  );
}
