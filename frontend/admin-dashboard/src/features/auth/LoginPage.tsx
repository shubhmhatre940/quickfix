import { useState, type FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { ApiClientError } from '../../api/client';
import { useAdminAuth } from '../../auth/useAdminAuth';

export function LoginPage() {
  const { principal, login } = useAdminAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [totpCode, setTotpCode] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (principal) {
    return <Navigate to="/" replace />;
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    if (!/^\d{6}$/.test(totpCode.trim())) {
      setError('Enter the 6-digit authenticator TOTP code.');
      return;
    }
    setSubmitting(true);
    try {
      await login(email.trim(), password, totpCode.trim());
      navigate('/', { replace: true });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Unable to sign in. Check your network connection and try again.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="qf-auth-shell">
      <section className="qf-card" aria-labelledby="admin-login-heading">
        <h1 id="admin-login-heading" style={{ marginTop: 0 }}>
          QuickFix Admin Sign In
        </h1>
        <p className="qf-muted">
          Authorised staff only. Password and TOTP MFA are verified by the backend.
        </p>

        {error && (
          <div className="qf-alert" role="alert">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="qf-field">
            <label htmlFor="admin-email">Work Email</label>
            <input
              id="admin-email"
              name="email"
              type="email"
              autoComplete="username"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className="qf-field">
            <label htmlFor="admin-password">Password</label>
            <input
              id="admin-password"
              name="password"
              type="password"
              autoComplete="current-password"
              required
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <div className="qf-field">
            <label htmlFor="admin-totp">Authenticator Code (6-digit TOTP MFA)</label>
            <input
              id="admin-totp"
              name="totpCode"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              required
              value={totpCode}
              onChange={(e) => setTotpCode(e.target.value)}
            />
          </div>

          <button
            className="qf-button"
            type="submit"
            disabled={submitting}
            style={{ width: '100%' }}
          >
            {submitting ? 'Signing in…' : 'Sign In'}
          </button>
        </form>
      </section>
    </main>
  );
}
