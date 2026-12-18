import { HypeResult, Platform } from '../api/models';

/** 36 windows of 5 seconds = the last 3 minutes, drawn as the tile's small graph. */
export const HISTORY_POINTS = 36;
/** How long a tile flashes after a highlight. */
export const FLASH_MS = 6000;
/** No score for this long (6 windows) = the tile says the stream is quiet. */
export const STALE_MS = 30_000;

/** What one tile of the multi-stream wall knows about its stream. Never mutated: each update makes a new tile. */
export interface WallTile {
  streamId: string;
  channel: string;
  platform: Platform;
  score: number | null;
  history: number[];
  highlights: number;
  lastHighlightAt: string | null;
  /** Time (ms) of the last score received, null before the first one. */
  updatedAt: number | null;
  /** Time (ms) until which the tile flashes. */
  flashUntil: number;
}

export function emptyTile(
  streamId: string,
  channel: string,
  platform: Platform,
  highlights = 0,
  lastHighlightAt: string | null = null,
): WallTile {
  return { streamId, channel, platform, score: null, history: [], highlights, lastHighlightAt, updatedAt: null, flashUntil: 0 };
}

/** A new 5-second verdict for this stream. `now` is the browser time in ms. */
export function applyResult(tile: WallTile, result: HypeResult, now: number): WallTile {
  return {
    ...tile,
    score: result.score,
    history: [...tile.history, result.score].slice(-HISTORY_POINTS),
    updatedAt: now,
    ...(result.highlight
      ? { highlights: tile.highlights + 1, lastHighlightAt: result.at, flashUntil: now + FLASH_MS }
      : {}),
  };
}

export function isFlashing(tile: WallTile, now: number): boolean {
  return now < tile.flashUntil;
}

export function isStale(tile: WallTile, now: number): boolean {
  return tile.updatedAt === null || now - tile.updatedAt > STALE_MS;
}
