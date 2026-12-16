import { detectPlatform } from './analyze-dialog';

describe('detectPlatform', () => {
  it('recognizes the 3 platforms', () => {
    expect(detectPlatform('https://www.twitch.tv/kamet0')).toBe('TWITCH');
    expect(detectPlatform('twitch.tv/videos/123')).toBe('TWITCH');
    expect(detectPlatform('https://kick.com/xqc')).toBe('KICK');
    expect(detectPlatform('https://www.youtube.com/watch?v=dQw4w9WgXcQ')).toBe('YOUTUBE');
    expect(detectPlatform('https://youtu.be/dQw4w9WgXcQ')).toBe('YOUTUBE');
  });

  it('returns null for anything else', () => {
    expect(detectPlatform('')).toBeNull();
    expect(detectPlatform('https://example.com/twitch.tv')).toBeNull();
  });
});
