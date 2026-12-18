import { downsample, findHighlights, hypePath, SAMPLE_STREAM } from './sample-stream';

describe('SAMPLE_STREAM', () => {
  it('covers three hours in 5-second windows with scores from 0 to 100', () => {
    expect(SAMPLE_STREAM.length).toBe((3 * 60 * 60) / 5);
    expect(SAMPLE_STREAM.every((p) => p.score >= 0 && p.score <= 100)).toBe(true);
    expect(SAMPLE_STREAM[1].seconds - SAMPLE_STREAM[0].seconds).toBe(5);
  });

  it('has exactly four highlights', () => {
    expect(findHighlights(SAMPLE_STREAM).length).toBe(4);
  });

  it('jumps like real chat: each highlight is saved on its peak window', () => {
    for (const h of findHighlights(SAMPLE_STREAM)) {
      const nearby = SAMPLE_STREAM.filter((p) => Math.abs(p.seconds - h.seconds) <= 60);
      expect(h.score).toBe(Math.max(...nearby.map((p) => p.score)));
    }
  });
});

describe('findHighlights', () => {
  const at = (scores: number[]) => scores.map((score, i) => ({ seconds: i * 5, score }));

  it('keeps windows that reach 50', () => {
    expect(findHighlights(at([10, 60, 20])).map((p) => p.seconds)).toEqual([5]);
  });

  it('keeps one highlight per moment: 30 s cooldown after each', () => {
    // 60 at 0 s, 70 at 5 s (cooldown), 80 at 30 s (cooldown over)
    expect(findHighlights(at([60, 70, 0, 0, 0, 0, 80])).map((p) => p.seconds)).toEqual([0, 30]);
  });
});

describe('downsample', () => {
  it('keeps each bucket\'s highest score at the bucket\'s start, so the line still reaches the end', () => {
    const points = [0, 30, 10, 90, 20, 5].map((score, i) => ({ seconds: i * 5, score }));
    expect(downsample(points, 3)).toEqual([
      { seconds: 0, score: 30 },
      { seconds: 10, score: 90 },
      { seconds: 20, score: 20 },
    ]);
  });
});

describe('hypePath', () => {
  it('runs left to right, with 100 at the top and 0 at the bottom', () => {
    const d = hypePath([{ seconds: 0, score: 0 }, { seconds: 5, score: 100 }], 200, 100);
    expect(d).toBe('M0 100 L200 0');
  });
});
