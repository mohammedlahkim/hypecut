import { describe, expect, it } from 'vitest';

import { WallTile, emptyTile } from './wall-tile';
import { nextZone } from './zone';

const NOW = 1_000_000;
const tile = (id: string, score: number | null, updatedAt = NOW): WallTile => ({ ...emptyTile(id, id, 'TWITCH'), score, updatedAt });
const long = { id: 'a', since: NOW - 60_000 };

describe('nextZone', () => {
  it('starts on the hottest stream, or on the first one while nothing is scored', () => {
    expect(nextZone({ id: null, since: 0 }, [tile('a', 10), tile('b', 40)], NOW).id).toBe('b');
    expect(nextZone({ id: null, since: 0 }, [tile('a', null), tile('b', null)], NOW).id).toBe('a');
    expect(nextZone({ id: null, since: 0 }, [], NOW).id).toBeNull();
  });

  it('switches to a stream that is hot and clearly hotter', () => {
    expect(nextZone(long, [tile('a', 20), tile('b', 70)], NOW)).toEqual({ id: 'b', since: NOW });
  });

  it('stays for a small difference, a lukewarm stream, or right after a switch', () => {
    expect(nextZone(long, [tile('a', 60), tile('b', 70)], NOW)).toBe(long);
    expect(nextZone(long, [tile('a', 5), tile('b', 45)], NOW)).toBe(long);
    const recent = { id: 'a', since: NOW - 10_000 };
    expect(nextZone(recent, [tile('a', 0), tile('b', 100)], NOW)).toBe(recent);
  });

  it('leaves a stream whose chat went quiet or that is no longer watched', () => {
    expect(nextZone(long, [tile('a', 90, NOW - 40_000), tile('b', 10)], NOW).id).toBe('b');
    expect(nextZone(long, [tile('b', 10)], NOW).id).toBe('b');
    expect(nextZone(long, [tile('a', 90, NOW - 40_000)], NOW)).toBe(long); // nowhere better to go
  });
});
