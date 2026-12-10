import { NavLink, Outlet } from 'react-router-dom';
import { useTechnicianAuth } from '../auth/useTechnicianAuth';
import { useLocationTracker } from '../features/location/useLocationTracker';
import { useI18n } from '../i18n/useI18n';
import { LanguageSwitcher } from './LanguageSwitcher';

function formatTime(iso?: string): string | null {
  if (!iso) return null;
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return null;
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
}

export function PortalLayout() {
  const { principal, logout } = useTechnicianAuth();
  const { t } = useI18n();
  const { presence, watchActive, networkLost, goOffline, actionBusy } = useLocationTracker();

  const sharingVisible = watchActive || Boolean(presence?.online);
  const isStale = presence?.locationState === 'STALE' || presence?.status === 'LOCATION_STALE';
  const isDegraded = presence?.locationState === 'DEGRADED';

  let bannerClass = 'qf-loc-banner qf-loc-banner--live';
  let bannerText = t.bannerLocationOn;
  if (networkLost) {
    bannerClass = 'qf-loc-banner qf-loc-banner--error';
    bannerText = t.bannerReconnecting;
  } else if (isStale) {
    bannerClass = 'qf-loc-banner qf-loc-banner--error';
    bannerText = t.bannerStaleWarning;
  } else if (isDegraded) {
    bannerClass = 'qf-loc-banner qf-loc-banner--warn';
    bannerText = t.bannerDegradedWarning;
  }

  const lastUpdateStr = formatTime(presence?.latestLocationAt) ?? t.neverUpdated;
  const accuracyStr =
    typeof presence?.latestAccuracyM === 'number'
      ? `${Math.round(presence.latestAccuracyM)} m`
      : '—';

  const navItems = [
    { to: '/', label: t.navDashboard, end: true },
    { to: '/profile', label: t.navProfile, end: false },
    { to: '/location', label: t.navLocation, end: false },
    { to: '/offers', label: t.navOffers, end: false },
    { to: '/earnings', label: t.navEarnings, end: false },
    { to: '/support', label: t.navSupport, end: false },
  ];

  const handleSignOut = async () => {
    if (watchActive || presence?.online) {
      await goOffline();
    }
    await logout();
  };

  return (
    <>
      {sharingVisible && (
        <div className={bannerClass} role="status" aria-live="polite" data-testid="location-banner">
          <div>
            <strong>{bannerText}</strong>
            <div style={{ fontSize: '0.78rem', fontWeight: 500 }}>
              {t.lastUpdated}: {lastUpdateStr} · {t.accuracyMeters}: {accuracyStr}
            </div>
          </div>
          <button
            type="button"
            className="qf-button qf-button--auto qf-button--danger"
            disabled={actionBusy}
            onClick={() => void goOffline()}
          >
            {t.goOfflineNow}
          </button>
        </div>
      )}

      <div className="qf-mobile-shell">
        <header className="qf-header">
          <div>
            <h1 style={{ margin: 0, fontSize: '1.35rem' }}>{t.appTitle}</h1>
            <p className="qf-muted" style={{ margin: '4px 0 0' }}>
              {principal?.displayName}{' '}
              <span className="qf-pill">{principal?.accountStatus ?? 'ACTIVE'}</span>
            </p>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
            <LanguageSwitcher />
            <button
              className="qf-button qf-button--secondary"
              type="button"
              onClick={() => void handleSignOut()}
            >
              {t.signOut}
            </button>
          </div>
        </header>

        <nav className="qf-nav" aria-label="Technician portal navigation">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) =>
                isActive ? 'qf-nav__link qf-nav__link--active' : 'qf-nav__link'
              }
            >
              {item.label}
            </NavLink>
          ))}
        </nav>

        <main>
          <Outlet />
        </main>
      </div>
    </>
  );
}
