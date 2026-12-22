import { Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AdminLayout } from './components/AdminLayout';
import { TestModeBanner } from './components/TestModeBanner';
import { LoginPage } from './features/auth/LoginPage';
import { CataloguePage } from './features/catalogue/CataloguePage';
import { LiveOperationsMapPage } from './features/live-map/LiveOperationsMapPage';
import { DashboardPage } from './features/overview/DashboardPage';
import { CancellationPoliciesPage } from './features/policies/CancellationPoliciesPage';
import { CommissionPoliciesPage } from './features/policies/CommissionPoliciesPage';
import { DispatchSettingsPage } from './features/policies/DispatchSettingsPage';
import { VisitFeesPage } from './features/pricing/VisitFeesPage';
import { TechniciansPage } from './features/technicians/TechniciansPage';

export function App() {
  return (
    <AuthProvider>
      <TestModeBanner />
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AdminLayout />}>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/live-map" element={<LiveOperationsMapPage />} />
            <Route path="/catalogue" element={<CataloguePage />} />
            <Route path="/pricing" element={<VisitFeesPage />} />
            <Route path="/policies/commission" element={<CommissionPoliciesPage />} />
            <Route path="/policies/cancellation" element={<CancellationPoliciesPage />} />
            <Route path="/policies/dispatch" element={<DispatchSettingsPage />} />
            <Route path="/technicians" element={<TechniciansPage />} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  );
}

export default App;
