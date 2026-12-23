import { describe, expect, it } from 'vitest';

import { captionTop, spokenWord } from './caption-look';

describe('caption look', () => {
  it('follows the measured time of each word', () => {
    const line = { start: 1, end: 3, text: 'No way', words: [1, 2.5] };
    expect([0.5, 1, 2.4, 2.5, 3].map((t) => spokenWord(line, t))).toEqual([0, 0, 0, 1, 1]);
  });

  it('shares the time when the number of words changed', () => {
    const line = { start: 0, end: 4, text: 'a bbb a', words: [0, 3] };
    expect([0.5, 1, 2.9, 3].map((t) => spokenWord(line, t))).toEqual([0, 1, 1, 2]);
  });

  it('puts the captions below the hook', () => {
    const look = { style: 'POP', color: 'GREEN', position: 'TOP' } as const;
    expect(captionTop(look, '', 'CROP')).toBeCloseTo((230 / 1920) * 100);
    expect(captionTop(look, 'x'.repeat(21), 'CROP')).toBeCloseTo((450 / 1920) * 100);
    expect(captionTop({ ...look, position: 'BOTTOM' }, '', 'CROP')).toBeNull();
  });
});
