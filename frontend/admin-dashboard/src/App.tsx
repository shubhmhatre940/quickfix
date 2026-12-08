import { Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { TestModeBanner } from './components/TestModeBanner';
import { LoginPage } from './features/auth/LoginPage';
import { DashboardPage } from './features/overview/DashboardPage';

export function App() {
  return (
    <AuthProvider>
      <TestModeBanner />
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<ProtectedRoute />}>
          <Route path="/" element={<DashboardPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  );
}

export default App;
