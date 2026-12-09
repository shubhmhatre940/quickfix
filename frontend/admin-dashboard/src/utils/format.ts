export function formatPaise(paise?: number | null): string {
  if (paise === undefined || paise === null) return '—';
  const rupees = (paise / 100).toFixed(2);
  return `₹${rupees} (${paise} paise)`;
}

export function formatBps(bps?: number | null): string {
  if (bps === undefined || bps === null) return '—';
  return `${(bps / 100).toFixed(2)}% (${bps} bps)`;
}

export function formatInstant(iso?: string | null): string {
  if (!iso) return 'Open-ended';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return (
    date.toLocaleString('en-IN', {
      timeZone: 'Asia/Kolkata',
      year: 'numeric',
      month: 'short',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }) + ' IST'
  );
}

export function defaultEffectiveFromLocal(): string {
  const now = new Date();
  now.setSeconds(0, 0);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(
    now.getHours()
  )}:${pad(now.getMinutes())}`;
}

export function localDateTimeToIso(value: string): string | undefined {
  if (!value.trim()) return undefined;
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return undefined;
  return parsed.toISOString();
}
