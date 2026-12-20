import { WallTile, isStale } from './wall-tile';

/** A stream is watched at least this long: switching every 5 seconds would be unwatchable. */
export const MIN_STAY_MS = 20_000;
/** Another stream takes the screen only when it is really hot... */
export const HOT_SCORE = 50;
/** ...and clearly hotter than this one. */
export const MARGIN = 15;

/** What the Hype Zone is showing, and since when (browser time in ms). */
export interface Zone {
  id: string | null;
  since: number;
}

/** Which stream to show now. Returns the same object when nothing changes. */
export function nextZone(zone: Zone, tiles: WallTile[], now: number): Zone {
  const live = tiles.filter((t) => t.score !== null && !isStale(t, now));
  const hottest = live.reduce<WallTile | null>((best, t) => (best && best.score! >= t.score! ? best : t), null);
  const current = tiles.find((t) => t.streamId === zone.id);

  if (!current) {
    const first = hottest ?? tiles[0];
    return first ? { id: first.streamId, since: now } : zone.id === null ? zone : { id: null, since: now };
  }
  if (!hottest || hottest === current || now - zone.since < MIN_STAY_MS) return zone;

  const quiet = !live.includes(current);
  const score = quiet ? 0 : current.score!;
  return quiet || (hottest.score! >= HOT_SCORE && hottest.score! >= score + MARGIN)
    ? { id: hottest.streamId, since: now }
    : zone;
}
