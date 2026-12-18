/**
 * Particle physics for the background fields: the pointer pushes particles away,
 * velocity fades out, particles wrap around the edges. Pure maths, no drawing.
 */
export interface Particle {
  x: number;
  y: number;
  vx: number;
  vy: number;
  /** 0..1, used by the drawing code for size and brightness */
  life: number;
}

export const POINTER_RADIUS = 120;
const PUSH = 0.9;
const DAMPING = 0.96;

export function spawnParticles(n: number, w: number, h: number, rand: () => number): Particle[] {
  return Array.from({ length: n }, () => ({
    x: rand() * w,
    y: rand() * h,
    vx: 0,
    vy: 0,
    life: 0.25 + rand() * 0.75,
  }));
}

/** dt in milliseconds; 16 is one frame at 60 fps. Moves the particles in place. */
export function stepParticles(
  ps: Particle[],
  pointer: { x: number; y: number } | null,
  dt: number,
  w: number,
  h: number,
): void {
  const k = dt / 16;
  const damping = Math.pow(DAMPING, k);
  for (const p of ps) {
    if (pointer) {
      const dx = p.x - pointer.x;
      const dy = p.y - pointer.y;
      const d = Math.hypot(dx, dy);
      if (d > 0 && d < POINTER_RADIUS) {
        const force = (1 - d / POINTER_RADIUS) * PUSH * k;
        p.vx += (dx / d) * force;
        p.vy += (dy / d) * force;
      }
    }
    p.x += p.vx * k;
    p.y += p.vy * k;
    p.vx *= damping;
    p.vy *= damping;
    if (p.x < 0) p.x += w;
    else if (p.x >= w) p.x -= w;
    if (p.y < 0) p.y += h;
    else if (p.y >= h) p.y -= h;
  }
}

/**
 * A slow, smooth flow direction (radians) at a point and time: layered sines,
 * cheap and seamless. The background fields drift particles along it.
 */
export function flowAngle(x: number, y: number, t: number, seed = 0): number {
  const s = seed * 0.37;
  return (
    Math.sin(x * 0.0021 + t * 0.00011 + s) * 1.6 +
    Math.cos(y * 0.0027 - t * 0.00009 + s * 1.3) * 1.4 +
    Math.sin((x + y) * 0.0011 + t * 0.00005) * 0.8
  );
}
