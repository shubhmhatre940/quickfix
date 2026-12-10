import { useState, type FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { TechnicianApiError } from '../../api/client';
import { useTechnicianAuth } from '../../auth/useTechnicianAuth';
import { LanguageSwitcher } from '../../components/LanguageSwitcher';
import { useI18n } from '../../i18n/useI18n';

export function LoginPage() {
  const { principal, login } = useTechnicianAuth();
  const { t } = useI18n();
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
      setError(t.phoneValidationError);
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
        setError(t.signInFailed);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="qf-mobile-shell">
      <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 12 }}>
        <LanguageSwitcher />
      </div>
      <section className="qf-card" aria-labelledby="tech-login-heading">
        <h1 id="tech-login-heading" style={{ marginTop: 0 }}>
          {t.loginHeading}
        </h1>
        <p className="qf-muted">{t.loginHelp}</p>

        {error && (
          <div className="qf-alert" role="alert">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="qf-field">
            <label htmlFor="tech-phone">{t.phoneLabel}</label>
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
            <label htmlFor="tech-password">{t.passwordLabel}</label>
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
            {submitting ? t.signingIn : t.signIn}
          </button>
        </form>
      </section>
    </main>
  );
}
