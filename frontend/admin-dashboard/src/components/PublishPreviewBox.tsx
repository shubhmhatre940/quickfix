import type { ReactNode } from 'react';

interface PublishPreviewBoxProps {
  title: string;
  summaryRows: Array<{ label: string; value: string }>;
  warningNote?: string;
  submitting: boolean;
  onConfirm: () => void;
  onCancel: () => void;
  children?: ReactNode;
}

export function PublishPreviewBox({
  title,
  summaryRows,
  warningNote,
  submitting,
  onConfirm,
  onCancel,
  children,
}: PublishPreviewBoxProps) {
  return (
    <section className="qf-preview-box" aria-label="Preview before publishing" role="region">
      <h3 style={{ marginTop: 0 }}>{title}</h3>
      <p className="qf-muted" style={{ marginTop: 0 }}>
        Review the exact values that will be persisted as a new immutable version and recorded in
        the audit log before publishing.
      </p>
      {warningNote && (
        <div className="qf-notice" role="status">
          {warningNote}
        </div>
      )}
      <dl className="qf-kv-list">
        {summaryRows.map((row) => (
          <div key={row.label} className="qf-kv-row">
            <dt>{row.label}</dt>
            <dd>{row.value}</dd>
          </div>
        ))}
      </dl>
      {children}
      <div className="qf-actions-row">
        <button className="qf-button" type="button" disabled={submitting} onClick={onConfirm}>
          {submitting ? 'Publishing…' : 'Confirm & Publish'}
        </button>
        <button
          className="qf-button qf-button--secondary"
          type="button"
          disabled={submitting}
          onClick={onCancel}
        >
          Back to Edit
        </button>
      </div>
    </section>
  );
}
