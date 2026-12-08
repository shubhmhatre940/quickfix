import { Navigate, Route, Routes } from 'react-router-dom';
import { TechnicianAuthProvider } from './auth/TechnicianAuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { TestModeBanner } from './components/TestModeBanner';
import { LoginPage } from './features/auth/LoginPage';
import { DashboardPage } from './features/presence/DashboardPage';

export function App() {
  return (
    <TechnicianAuthProvider>
      <TestModeBanner />
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<ProtectedRoute />}>
          <Route path="/" element={<DashboardPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </TechnicianAuthProvider>
  );
}

export default App;
