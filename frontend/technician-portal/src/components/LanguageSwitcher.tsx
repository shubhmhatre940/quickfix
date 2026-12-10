import type { Locale } from '../i18n/translations';
import { useI18n } from '../i18n/useI18n';

const LOCALE_OPTIONS: { code: Locale; label: string }[] = [
  { code: 'en', label: 'EN' },
  { code: 'hi', label: 'हिंदी' },
  { code: 'mr', label: 'मराठी' },
];

export function LanguageSwitcher() {
  const { locale, setLocale, t } = useI18n();

  return (
    <div className="qf-lang-group" role="group" aria-label={t.languageLabel}>
      {LOCALE_OPTIONS.map((option) => (
        <button
          key={option.code}
          type="button"
          className={locale === option.code ? 'qf-lang-btn qf-lang-btn--active' : 'qf-lang-btn'}
          aria-pressed={locale === option.code}
          onClick={() => setLocale(option.code)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
