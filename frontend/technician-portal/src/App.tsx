import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { TechnicianAuthProvider } from './auth/TechnicianAuthContext';
import { PortalLayout } from './components/PortalLayout';
import { TestModeBanner } from './components/TestModeBanner';
import { LoginPage } from './features/auth/LoginPage';
import { EarningsDuesPage } from './features/commission/EarningsDuesPage';
import { LocationSharingPage } from './features/location/LocationSharingPage';
import { LocationTrackerProvider } from './features/location/LocationTrackerContext';
import { OffersAndJobsPage } from './features/offers/OffersAndJobsPage';
import { DashboardPage } from './features/presence/DashboardPage';
import { ProfileSkillsPage } from './features/profile/ProfileSkillsPage';
import { SupportPage } from './features/support/SupportPage';
import { I18nProvider } from './i18n/I18nContext';

export function App() {
  return (
    <I18nProvider>
      <TechnicianAuthProvider>
        <LocationTrackerProvider>
          <TestModeBanner />
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route element={<ProtectedRoute />}>
              <Route element={<PortalLayout />}>
                <Route path="/" element={<DashboardPage />} />
                <Route path="/profile" element={<ProfileSkillsPage />} />
                <Route path="/location" element={<LocationSharingPage />} />
                <Route path="/offers" element={<OffersAndJobsPage />} />
                <Route path="/earnings" element={<EarningsDuesPage />} />
                <Route path="/support" element={<SupportPage />} />
              </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </LocationTrackerProvider>
      </TechnicianAuthProvider>
    </I18nProvider>
  );
}

export default App;
