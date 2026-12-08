import { Navigate, Outlet } from 'react-router-dom';
import { useAdminAuth } from './useAdminAuth';

export function ProtectedRoute() {
  const { principal, loading } = useAdminAuth();

  if (loading) {
    return (
      <main className="qf-auth-shell" aria-busy="true">
        <p className="qf-muted">Verifying admin session with server…</p>
      </main>
    );
  }

  if (!principal) {
    return <Navigate to="/login" replace />;
  }

  return <Outlet />;
}
