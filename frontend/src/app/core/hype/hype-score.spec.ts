import { hypeScore, isHighlightWindow } from './hype-score';

/** Mirrors backend HypeDetector: the homepage demo must score exactly like the real detector. */
describe('hypeScore', () => {
  it('is 0 when chat is as busy as usual', () => {
    expect(hypeScore({ messages: 20, chatters: 10 }, { messages: 20, chatters: 10 })).toBe(0);
  });

  it('is 100 when messages and chatters are both 4 times the usual', () => {
    expect(hypeScore({ messages: 80, chatters: 40 }, { messages: 20, chatters: 10 })).toBe(100);
  });

  it('needs both to rise: one spammer (messages x4, chatters x1) scores 33', () => {
    expect(hypeScore({ messages: 80, chatters: 10 }, { messages: 20, chatters: 10 })).toBe(33);
  });

  it('treats a silent channel as 1 message and 1 chatter, never divides by zero', () => {
    expect(hypeScore({ messages: 4, chatters: 4 }, { messages: 0, chatters: 0 })).toBe(100);
  });

  it('never goes below 0 or above 100', () => {
    expect(hypeScore({ messages: 2, chatters: 1 }, { messages: 20, chatters: 10 })).toBe(0);
    expect(hypeScore({ messages: 900, chatters: 400 }, { messages: 20, chatters: 10 })).toBe(100);
  });
});

describe('isHighlightWindow', () => {
  it('needs a score of 50 and at least 10 messages', () => {
    expect(isHighlightWindow(50, 10)).toBe(true);
    expect(isHighlightWindow(49, 50)).toBe(false);
    expect(isHighlightWindow(90, 9)).toBe(false);
  });
});
