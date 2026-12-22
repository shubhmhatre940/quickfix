import { Route, Routes } from 'react-router-dom';
import { CustomerTrackingPage } from './features/tracking/CustomerTrackingPage';

export function App() {
  return (
    <Routes>
      <Route path="/track/:token" element={<CustomerTrackingPage />} />
      <Route path="*" element={<CustomerTrackingPage />} />
    </Routes>
  );
}

export default App;
