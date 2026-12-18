import { spawnParticles, stepParticles, Particle } from './particles';
import { seeded } from './random';

const still = (x: number, y: number): Particle => ({ x, y, vx: 0, vy: 0, life: 1 });

describe('particles', () => {
  it('spawns the requested number inside the canvas', () => {
    const ps = spawnParticles(50, 300, 200, seeded(3));
    expect(ps.length).toBe(50);
    for (const p of ps) {
      expect(p.x).toBeGreaterThanOrEqual(0);
      expect(p.x).toBeLessThanOrEqual(300);
      expect(p.y).toBeGreaterThanOrEqual(0);
      expect(p.y).toBeLessThanOrEqual(200);
    }
  });

  it('pushes a nearby particle away from the pointer', () => {
    const p = still(150, 100);
    stepParticles([p], { x: 100, y: 100 }, 16, 400, 300);
    expect(p.x).toBeGreaterThan(150);
  });

  it('leaves far particles alone', () => {
    const p = still(390, 100);
    stepParticles([p], { x: 100, y: 100 }, 16, 400, 300);
    expect(p.x).toBe(390);
  });

  it('wraps a particle that leaves the right edge to the left', () => {
    const p: Particle = { x: 399, y: 50, vx: 1, vy: 0, life: 1 };
    stepParticles([p], null, 16, 400, 300);
    expect(p.x).toBeLessThan(20);
  });

  it('slows particles down over time', () => {
    const p: Particle = { x: 100, y: 100, vx: 0.5, vy: 0, life: 1 };
    stepParticles([p], null, 16, 400, 300);
    expect(Math.abs(p.vx)).toBeLessThan(0.5);
  });
});
