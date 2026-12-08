import { Navigate, Outlet } from 'react-router-dom';
import { useTechnicianAuth } from './useTechnicianAuth';

export function ProtectedRoute() {
  const { principal, loading } = useTechnicianAuth();

  if (loading) {
    return (
      <main className="qf-mobile-shell" aria-busy="true">
        <p className="qf-muted">Checking technician session with server…</p>
      </main>
    );
  }

  if (!principal) {
    return <Navigate to="/login" replace />;
  }

  return <Outlet />;
}
