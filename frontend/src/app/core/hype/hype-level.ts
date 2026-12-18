/**
 * The 4 visual levels of a hype score (0-100), used everywhere for colors:
 * Heat scale, like a thermal camera: blue = normal chat, violet = warming up, pink = highlight territory, lemon = viral.
 * 50 is the backend's highlight threshold, so "high" and "viral" are always highlights.
 */
export type HypeLevel = 'calm' | 'rising' | 'high' | 'viral';

export function hypeLevel(score: number): HypeLevel {
  if (score >= 75) return 'viral';
  if (score >= 50) return 'high';
  if (score >= 25) return 'rising';
  return 'calm';
}

export const HYPE_LEVEL_LABEL: Record<HypeLevel, string> = {
  calm: 'Calm',
  rising: 'Rising',
  high: 'Hype',
  viral: 'Viral',
};

/** Same colors as the CSS tokens, for Chart.js (which cannot read CSS variables). */
export const HYPE_LEVEL_COLOR: Record<HypeLevel, string> = {
  calm: '#6f7dff',
  rising: '#c45cff',
  high: '#ff3d8b',
  viral: '#ffd23f',
};
