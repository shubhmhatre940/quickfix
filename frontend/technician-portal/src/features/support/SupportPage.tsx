import { useEffect, useState, type FormEvent } from 'react';
import {
  technicianApi,
  TechnicianApiError,
  type CreateSupportTicketRequest,
  type SupportTicketResponse,
} from '../../api/client';
import { useI18n } from '../../i18n/useI18n';

const CATEGORIES: CreateSupportTicketRequest['category'][] = [
  'LOCATION_ISSUE',
  'CUSTOMER_DISPUTE',
  'PAYMENT_MISMATCH',
  'SAFETY_CONCERN',
  'AVAILABILITY_PROBLEM',
  'OTHER',
];

export function SupportPage() {
  const { t } = useI18n();
  const [tickets, setTickets] = useState<SupportTicketResponse[]>([]);
  const [category, setCategory] =
    useState<CreateSupportTicketRequest['category']>('LOCATION_ISSUE');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    technicianApi
      .listSupportTickets()
      .then((list) => {
        if (active) setTickets(list);
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    setSuccess(null);
    if (description.trim().length < 5) {
      setError('Please enter at least 5 characters describing the issue.');
      return;
    }
    setSubmitting(true);
    try {
      const created = await technicianApi.submitSupportTicket({
        category,
        description: description.trim(),
      });
      setTickets((prev) => [created, ...prev]);
      setDescription('');
      setSuccess(t.supportSubmitted);
    } catch (err) {
      setError(err instanceof TechnicianApiError ? err.message : 'Unable to submit ticket.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <section className="qf-card" aria-labelledby="support-heading">
        <h2 id="support-heading" style={{ marginTop: 0, fontSize: '1.15rem' }}>
          {t.supportHeading}
        </h2>

        {error && (
          <div className="qf-alert" role="alert">
            {error}
          </div>
        )}
        {success && (
          <div className="qf-alert qf-alert--ok" role="status">
            {success}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="qf-field">
            <label htmlFor="support-category">{t.supportCategoryLabel}</label>
            <select
              id="support-category"
              value={category}
              onChange={(e) =>
                setCategory(e.target.value as CreateSupportTicketRequest['category'])
              }
            >
              {CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>
                  {cat.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
          </div>

          <div className="qf-field">
            <label htmlFor="support-description">{t.supportDescriptionLabel}</label>
            <textarea
              id="support-description"
              rows={4}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              required
              minLength={5}
            />
          </div>

          <button type="submit" className="qf-button" disabled={submitting}>
            {t.supportSubmitButton}
          </button>
        </form>
      </section>

      <section className="qf-card" aria-labelledby="ticket-history-heading">
        <h3 id="ticket-history-heading" style={{ marginTop: 0, fontSize: '1rem' }}>
          {t.supportHistoryHeading}
        </h3>
        {tickets.length === 0 ? (
          <p className="qf-muted">{t.noSupportTickets}</p>
        ) : (
          <ul className="qf-list">
            {tickets.map((ticket) => (
              <li key={ticket.id}>
                <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                  <strong>{ticket.category?.replace(/_/g, ' ')}</strong>
                  <span className="qf-pill">{ticket.status ?? 'OPEN'}</span>
                </div>
                <p style={{ margin: '6px 0 4px' }}>{ticket.description}</p>
                <div className="qf-muted">
                  {ticket.createdAt ? new Date(ticket.createdAt).toLocaleString() : ''}
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
