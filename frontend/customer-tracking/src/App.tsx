import { Route, Routes, useParams } from 'react-router-dom';

function TrackingPlaceholder() {
  const { token } = useParams();
  return (
    <main className="qf-tracking-shell">
      <section className="qf-card" aria-labelledby="tracking-heading">
        <h1 id="tracking-heading" style={{ marginTop: 0 }}>
          QuickFix Live Tracking
        </h1>
        <p className="qf-muted">
          {token
            ? 'PLACEHOLDER — Booking-scoped signed tracking links and live/last-updated map state will be activated in Phase 5.'
            : 'Open the secure tracking link sent to you on WhatsApp after a technician accepts your booking.'}
        </p>
        <p className="qf-muted" style={{ marginBottom: 0 }}>
          Only your assigned technician is ever shown here, and tracking closes automatically once
          your job ends.
        </p>
      </section>
    </main>
  );
}

export function App() {
  return (
    <>
      <div className="qf-banner" role="status">
        TEST MODE / PLACEHOLDER — Live tracking map arrives in Phase 5.
      </div>
      <Routes>
        <Route path="/track/:token" element={<TrackingPlaceholder />} />
        <Route path="*" element={<TrackingPlaceholder />} />
      </Routes>
    </>
  );
}

export default App;
