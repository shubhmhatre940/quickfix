import { useState, type FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { TechnicianApiError } from '../../api/client';
import { useTechnicianAuth } from '../../auth/useTechnicianAuth';

export function LoginPage() {
  const { principal, login } = useTechnicianAuth();
  const navigate = useNavigate();

  const [phoneE164, setPhoneE164] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (principal) {
    return <Navigate to="/" replace />;
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    if (!/^\+[1-9]\d{7,14}$/.test(phoneE164.trim())) {
      setError('Enter your registered phone number in E.164 format (e.g. +919000000001).');
      return;
    }
    setSubmitting(true);
    try {
      await login(phoneE164.trim(), password);
      navigate('/', { replace: true });
    } catch (err) {
      if (err instanceof TechnicianApiError) {
        setError(err.message);
      } else {
        setError('Unable to sign in. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="qf-mobile-shell">
      <section className="qf-card" aria-labelledby="tech-login-heading">
        <h1 id="tech-login-heading" style={{ marginTop: 0 }}>
          QuickFix Technician Portal
        </h1>
        <p className="qf-muted">
          Sign in with your verified phone number. Only approved and active technicians can go
          online.
        </p>

        {error && (
          <div className="qf-alert" role="alert">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="qf-field">
            <label htmlFor="tech-phone">Registered Phone (E.164)</label>
            <input
              id="tech-phone"
              name="phoneE164"
              type="tel"
              placeholder="+919000000001"
              autoComplete="tel"
              required
              value={phoneE164}
              onChange={(e) => setPhoneE164(e.target.value)}
            />
          </div>

          <div className="qf-field">
            <label htmlFor="tech-password">Password</label>
            <input
              id="tech-password"
              name="password"
              type="password"
              autoComplete="current-password"
              required
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button className="qf-button" type="submit" disabled={submitting}>
            {submitting ? 'Signing in…' : 'Sign In'}
          </button>
        </form>
      </section>
    </main>
  );
}
