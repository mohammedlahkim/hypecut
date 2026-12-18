import { describe, expect, it } from 'vitest';

import { HypeResult } from '../api/models';
import { FLASH_MS, HISTORY_POINTS, STALE_MS, applyResult, emptyTile, isFlashing, isStale } from './wall-tile';

const result = (score: number, highlight = false, at = '2026-12-18T20:00:00Z'): HypeResult => ({
  streamId: 's1',
  channel: 'n3on',
  at,
  score,
  messages: 40,
  avgMessages: 12,
  uniqueChatters: 20,
  avgChatters: 8,
  warmingUp: false,
  highlight,
});

describe('wall tile', () => {
  it('starts empty: no score, no history, nothing to flash', () => {
    const tile = emptyTile('s1', 'n3on', 'KICK');
    expect(tile.score).toBeNull();
    expect(tile.history).toEqual([]);
    expect(isFlashing(tile, 0)).toBe(false);
  });

  it('takes the newest score and adds it to the history', () => {
    const tile = applyResult(applyResult(emptyTile('s1', 'n3on', 'KICK'), result(12), 1000), result(40), 6000);
    expect(tile.score).toBe(40);
    expect(tile.history).toEqual([12, 40]);
    expect(tile.updatedAt).toBe(6000);
  });

  it('keeps only the last 3 minutes of history (36 windows of 5 s)', () => {
    let tile = emptyTile('s1', 'n3on', 'KICK');
    for (let i = 0; i < HISTORY_POINTS + 5; i++) tile = applyResult(tile, result(i), i * 5000);
    expect(HISTORY_POINTS).toBe(36);
    expect(tile.history.length).toBe(36);
    expect(tile.history[0]).toBe(5);
    expect(tile.history.at(-1)).toBe(40);
  });

  it('counts a highlight, remembers when it happened and flashes for a few seconds', () => {
    const before = emptyTile('s1', 'n3on', 'KICK', 2, '2026-12-18T19:00:00Z');
    const tile = applyResult(before, result(82, true, '2026-12-18T20:00:00Z'), 10_000);
    expect(tile.highlights).toBe(3);
    expect(tile.lastHighlightAt).toBe('2026-12-18T20:00:00Z');
    expect(isFlashing(tile, 10_000 + FLASH_MS - 1)).toBe(true);
    expect(isFlashing(tile, 10_000 + FLASH_MS)).toBe(false);
  });

  it('does not count or flash an ordinary score', () => {
    const tile = applyResult(emptyTile('s1', 'n3on', 'KICK', 2), result(30), 10_000);
    expect(tile.highlights).toBe(2);
    expect(isFlashing(tile, 10_000)).toBe(false);
  });

  it('is stale before any score and when no score came for a while', () => {
    const tile = applyResult(emptyTile('s1', 'n3on', 'KICK'), result(30), 10_000);
    expect(isStale(emptyTile('s1', 'n3on', 'KICK'), 10_000)).toBe(true);
    expect(isStale(tile, 10_000 + STALE_MS)).toBe(false);
    expect(isStale(tile, 10_000 + STALE_MS + 1)).toBe(true);
  });
});
