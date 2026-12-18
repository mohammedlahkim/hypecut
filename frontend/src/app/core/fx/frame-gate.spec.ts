import { particleBudget, shouldAnimate } from './frame-gate';

describe('shouldAnimate', () => {
  it('animates only when the tab is visible and motion is allowed', () => {
    expect(shouldAnimate({ hidden: false, reducedMotion: false })).toBe(true);
    expect(shouldAnimate({ hidden: true, reducedMotion: false })).toBe(false);
    expect(shouldAnimate({ hidden: false, reducedMotion: true })).toBe(false);
  });
});

describe('particleBudget', () => {
  it('gives phones fewer particles than desktops', () => {
    expect(particleBudget(390, 844, 1)).toBeLessThan(particleBudget(1440, 900, 1));
  });

  it('gives no particles to an empty or collapsed canvas', () => {
    expect(particleBudget(0, 500, 1)).toBe(0);
    expect(particleBudget(-20, 500, 1)).toBe(0);
    expect(particleBudget(800, 600, 0)).toBe(0);
  });

  it('never goes above 400', () => {
    expect(particleBudget(5120, 2880, 3)).toBe(400);
  });
});
