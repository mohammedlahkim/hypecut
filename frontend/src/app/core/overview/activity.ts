import { Highlight } from '../api/models';
import { DayActivity } from '../../shared/hype-peaks-chart/hype-peaks-chart';

/** Highlights grouped by local day over the last `days` days (oldest first, today last). */
export function dailyActivity(highlights: Highlight[], days = 14, now: Date = new Date()): DayActivity[] {
  const key = (d: Date) => `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
  const result: (DayActivity & { key: string })[] = [];
  for (let i = days - 1; i >= 0; i--) {
    const day = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
    result.push({
      key: key(day),
      label: day.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }),
      highlights: 0,
      best: null,
    });
  }
  const byKey = new Map(result.map((d) => [d.key, d]));
  for (const h of highlights) {
    const day = byKey.get(key(new Date(h.detectedAt)));
    if (day) {
      day.highlights++;
      if (!h.manual) day.best = Math.max(day.best ?? 0, h.hypeScore);
    }
  }
  return result.map(({ key: _, ...day }) => day);
}
