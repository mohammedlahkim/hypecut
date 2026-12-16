import { formatTime, parseTime } from './time';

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
