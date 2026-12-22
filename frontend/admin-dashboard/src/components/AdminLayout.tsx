import { NavLink, Outlet } from 'react-router-dom';
import { useAdminAuth } from '../auth/useAdminAuth';

const NAV_ITEMS = [
  { to: '/', label: 'Overview', end: true },
  { to: '/live-map', label: 'Live Operations Map', end: false },
  { to: '/catalogue', label: 'Service Catalogue', end: false },
  { to: '/pricing', label: 'Pricing & Visit Fees', end: false },
  { to: '/policies/commission', label: 'Commission & Policies', end: false },
  { to: '/policies/cancellation', label: 'Cancellation Rules', end: false },
  { to: '/policies/dispatch', label: 'Dispatch Settings', end: false },
  { to: '/technicians', label: 'Technicians & Presence', end: false },
];

export function AdminLayout() {
  const { principal, logout } = useAdminAuth();

  return (
    <div className="qf-layout">
      <header className="qf-topbar">
        <div>
          <h1 style={{ margin: 0, fontSize: '1.5rem' }}>QuickFix Admin Dashboard</h1>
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

      <nav className="qf-nav" aria-label="Admin configuration sections">
        {NAV_ITEMS.map((item) => (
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
  );
}
