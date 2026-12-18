/** Effects only move when someone can see them and has not asked for less motion. */
export function shouldAnimate(env: { hidden: boolean; reducedMotion: boolean }): boolean {
  return !env.hidden && !env.reducedMotion;
}

/** Reads the real browser state for shouldAnimate (safe on the server and in tests). */
export function browserMotionEnv(): { hidden: boolean; reducedMotion: boolean } {
  const hidden = typeof document !== 'undefined' && document.hidden;
  const reducedMotion =
    typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
  return { hidden, reducedMotion };
}

export const MAX_PARTICLES = 400;

/**
 * How many particles a canvas gets: about one per 100x100 px, times a density,
 * so phones get far fewer than big screens. Never more than MAX_PARTICLES.
 */
export function particleBudget(width: number, height: number, density: number): number {
  if (width <= 0 || height <= 0 || density <= 0) return 0;
  return Math.min(MAX_PARTICLES, Math.round(((width * height) / 1e4) * density));
}
