import { Highlight } from '../api/models';
import { dailyActivity } from './activity';

const highlight = (detectedAt: string, hypeScore: number) => ({ detectedAt, hypeScore }) as Highlight;

describe('dailyActivity', () => {
  const now = new Date(2026, 11, 16, 20, 0); // Dec 16, local time

  it('returns one entry per day, today last', () => {
    const days = dailyActivity([], 7, now);
    expect(days).toHaveLength(7);
    expect(days.every((d) => d.highlights === 0 && d.best === null)).toBe(true);
  });

  it('counts highlights per day and keeps the best score', () => {
    const days = dailyActivity(
      [
        highlight(new Date(2026, 11, 16, 18, 0).toISOString(), 62),
        highlight(new Date(2026, 11, 16, 19, 0).toISOString(), 88),
        highlight(new Date(2026, 11, 15, 12, 0).toISOString(), 51),
        highlight(new Date(2026, 10, 1, 12, 0).toISOString(), 99), // too old: ignored
      ],
      7,
      now,
    );
    expect(days.at(-1)).toMatchObject({ highlights: 2, best: 88 });
    expect(days.at(-2)).toMatchObject({ highlights: 1, best: 51 });
    expect(days.reduce((sum, d) => sum + d.highlights, 0)).toBe(3);
  });
});
