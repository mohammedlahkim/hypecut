/**
 * Waveform maths for the live hype waveform. The rhythm hides the detector's own numbers:
 * a 5-second beat (one chat window) and a full swing at score 100.
 */
export const IDLE_LEVEL = 0.05;
export const BEAT_MS = 5000;

/** How wide the wave swings (0..1) for a hype score. No score yet = a quiet idle line. */
export function waveformLevel(score: number | null): number {
  if (score === null) return IDLE_LEVEL;
  const s = Math.min(Math.max(score, 0), 100) / 100;
  return IDLE_LEVEL + (1 - IDLE_LEVEL) * Math.pow(s, 1.2);
}

/**
 * Height (-1..1) of the wave at sample i and time t (ms). Three layered sines,
 * breathing on the 5-second beat. The weights add up to 1, so it never leaves -level..level.
 */
export function wavePoint(i: number, t: number, level: number, seed: number): number {
  const beat = 0.75 + 0.25 * Math.cos((2 * Math.PI * t) / BEAT_MS);
  const wave =
    0.55 * Math.sin(i * 0.12 + t * 0.004 + seed) +
    0.3 * Math.sin(i * 0.31 - t * 0.007 + seed * 2.1) +
    0.15 * Math.sin(i * 0.77 + t * 0.013 + seed * 0.7);
  return level * beat * wave;
}
