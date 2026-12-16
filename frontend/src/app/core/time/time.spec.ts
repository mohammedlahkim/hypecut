import { formatTime, fromLocalInput, parseTime, timeAgo, toLocalInput } from './time';

describe('parseTime', () => {
  it('reads seconds, m:ss and h:mm:ss', () => {
    expect(parseTime('95')).toBe(95);
    expect(parseTime('1:35')).toBe(95);
    expect(parseTime('1:02:03')).toBe(3723);
    expect(parseTime(' 12.5 ')).toBe(12.5);
  });

  it('refuses anything else', () => {
    for (const bad of ['', 'abc', '1:', '-5', '1:2:3:4', '1,5']) {
      expect(parseTime(bad)).toBeNull();
    }
  });
});

describe('formatTime', () => {
  it('writes m:ss, or h:mm:ss after an hour', () => {
    expect(formatTime(5)).toBe('0:05');
    expect(formatTime(95)).toBe('1:35');
    expect(formatTime(3723)).toBe('1:02:03');
  });
});

describe('datetime-local conversion', () => {
  it('goes back and forth without losing the time', () => {
    const iso = '2026-12-16T18:05:30.000Z';
    expect(fromLocalInput(toLocalInput(iso))).toBe(iso);
  });

  it('returns null for an empty or invalid value', () => {
    expect(fromLocalInput('')).toBeNull();
    expect(fromLocalInput('not a date')).toBeNull();
  });
});

describe('timeAgo', () => {
  const now = new Date('2026-12-16T20:00:00Z');

  it('says how long ago, in the biggest useful unit', () => {
    expect(timeAgo('2026-12-16T19:59:30Z', now)).toBe('just now');
    expect(timeAgo('2026-12-16T19:55:00Z', now)).toBe('5 min ago');
    expect(timeAgo('2026-12-16T17:00:00Z', now)).toBe('3 h ago');
    expect(timeAgo('2026-12-14T20:00:00Z', now)).toBe('2 d ago');
  });
});
