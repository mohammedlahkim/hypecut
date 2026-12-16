/**
 * Reads a time typed by a human: "95", "1:35" or "1:02:03" (h:mm:ss). Decimals allowed ("12.5").
 * Returns seconds, or null when the text is not a valid time.
 */
export function parseTime(text: string): number | null {
  const parts = text.trim().split(':');
  if (parts.length > 3 || parts.some((part) => !/^\d+(\.\d+)?$/.test(part))) {
    return null;
  }
  // "1:02:03" → ((1 × 60) + 2) × 60 + 3
  return parts.reduce((total, part) => total * 60 + Number(part), 0);
}

/** 95 → "1:35", 3723 → "1:02:03". */
export function formatTime(totalSeconds: number): string {
  const seconds = Math.floor(totalSeconds % 60);
  const minutes = Math.floor(totalSeconds / 60) % 60;
  const hours = Math.floor(totalSeconds / 3600);
  const ss = String(seconds).padStart(2, '0');
  return hours > 0 ? `${hours}:${String(minutes).padStart(2, '0')}:${ss}` : `${minutes}:${ss}`;
}

const pad = (n: number) => String(n).padStart(2, '0');

/** ISO instant → value of an <input type="datetime-local" step="1"> in the browser's time zone. */
export function toLocalInput(iso: string): string {
  const d = new Date(iso);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
}

/** Value of a datetime-local input (local time) → ISO instant, or null if empty/invalid. */
export function fromLocalInput(value: string): string | null {
  if (!value) {
    return null;
  }
  const date = new Date(value); // a date-time without zone is read as local time
  return Number.isNaN(date.getTime()) ? null : date.toISOString();
}
