import { HIGHLIGHT_SCORE } from '../../core/hype/hype-score';

/**
 * A made-up three-hour stream for the homepage: hype scores every 5 seconds, with four moments where chat explodes
 * and one that comes close but stays under the highlight line. Always labeled "Sample stream" on the page.
 */
export interface HypePoint {
  seconds: number;
  score: number;
}

const WINDOW_SECONDS = 5;
const COOLDOWN_SECONDS = 30;

/** Small seeded random generator: the sample is the same on every visit and in every test. */
function seeded(seed: number): () => number {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** [time of the peak in seconds, peak score]: four highlights and one near miss (42). */
const MOMENTS: [number, number][] = [
  [24 * 60 + 10, 64],
  [67 * 60 + 35, 88],
  [92 * 60 + 5, 42],
  [112 * 60 + 20, 73],
  [161 * 60 + 5, 97],
];

function buildSample(): HypePoint[] {
  const random = seeded(20261218);
  const count = (3 * 60 * 60) / WINDOW_SECONDS;
  const points: HypePoint[] = [];
  let drift = 8;
  for (let i = 0; i < count; i++) {
    const seconds = i * WINDOW_SECONDS;
    drift = Math.min(Math.max(drift + (random() - 0.5) * 6, 0), 26);
    let score = drift + random() * 6;
    for (const [peakAt, peak] of MOMENTS) {
      // Chat explodes in one window and calms down over the next few: a steep rise, a slower fall.
      const windowsAway = (seconds - peakAt) / WINDOW_SECONDS;
      const width = windowsAway < 0 ? 0.8 : 6;
      score = Math.max(score, peak * Math.exp(-(windowsAway * windowsAway) / width));
    }
    points.push({ seconds, score: Math.round(Math.min(score, 100)) });
  }
  return points;
}

export const SAMPLE_STREAM: HypePoint[] = buildSample();

/** The windows that become highlights: score 50 or more, then 30 s of cooldown (like the backend). */
export function findHighlights(points: HypePoint[]): HypePoint[] {
  const highlights: HypePoint[] = [];
  let last = -Infinity;
  for (const point of points) {
    if (point.score >= HIGHLIGHT_SCORE && point.seconds >= last + COOLDOWN_SECONDS) {
      highlights.push(point);
      last = point.seconds;
    }
  }
  return highlights;
}

/** Keeps the highest score of each bucket (at the bucket's start), so peaks survive when a long stream is drawn in few points. */
export function downsample(points: HypePoint[], buckets: number): HypePoint[] {
  const size = Math.ceil(points.length / buckets);
  const out: HypePoint[] = [];
  for (let i = 0; i < points.length; i += size) {
    const bucket = points.slice(i, i + size);
    out.push({ seconds: bucket[0].seconds, score: Math.max(...bucket.map((p) => p.score)) });
  }
  return out;
}

/** SVG path: time runs left to right, score 100 at the top and 0 at the bottom. */
export function hypePath(points: HypePoint[], width: number, height: number): string {
  const first = points[0].seconds;
  const span = Math.max(points[points.length - 1].seconds - first, 1);
  const round = (n: number) => +n.toFixed(1);
  return points
    .map((p, i) => {
      const x = round(((p.seconds - first) / span) * width);
      const y = round(height - (p.score / 100) * height);
      return `${i === 0 ? 'M' : 'L'}${x} ${y}`;
    })
    .join(' ');
}

/** 4210 → "1:10:10" */
export function clock(seconds: number): string {
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = seconds % 60;
  return `${h}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}
