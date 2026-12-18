import { waveformLevel, wavePoint } from './waveform';

describe('waveformLevel', () => {
  it('idles at a small swing when there is no score yet', () => {
    expect(waveformLevel(null)).toBe(0.05);
  });

  it('keeps the idle swing at score 0 and reaches full swing at 100', () => {
    expect(waveformLevel(0)).toBeGreaterThanOrEqual(0.05);
    expect(waveformLevel(100)).toBe(1);
  });

  it('grows with the score', () => {
    let last = -1;
    for (let s = 0; s <= 100; s += 5) {
      const v = waveformLevel(s);
      expect(v).toBeGreaterThanOrEqual(last);
      last = v;
    }
  });

  it('clamps scores outside 0-100', () => {
    expect(waveformLevel(250)).toBe(1);
    expect(waveformLevel(-20)).toBe(waveformLevel(0));
  });
});

describe('wavePoint', () => {
  it('stays between -1 and 1 at any level', () => {
    for (const level of [0, 0.05, 0.5, 1]) {
      for (let i = 0; i < 200; i += 7) {
        for (let t = 0; t < 20000; t += 1300) {
          const v = wavePoint(i, t, level, 3);
          expect(v).toBeGreaterThanOrEqual(-1);
          expect(v).toBeLessThanOrEqual(1);
        }
      }
    }
  });

  it('swings wider when the level is higher', () => {
    const swing = (level: number) => {
      let max = 0;
      for (let i = 0; i < 200; i++) max = Math.max(max, Math.abs(wavePoint(i, 1000, level, 3)));
      return max;
    };
    expect(swing(1)).toBeGreaterThan(swing(0.1));
  });
});
