import { Stream } from './api/models';
import { platformUrl, playerUrl, thumbnailUrl } from './player-url';

function stream(platform: Stream['platform'], sourceType: Stream['sourceType'], externalId: string): Stream {
  return { id: '1', platform, sourceType, externalId, title: null, recordingVideo: null, recordingStartedAt: null,
  obsAutoClip: false, momentAction: 'VIDEO', createdAt: '', updatedAt: '' };
}

describe('playerUrl', () => {
  it('embeds a Twitch live channel with the page domain as parent', () => {
    expect(playerUrl(stream('TWITCH', 'LIVE', 'kamet0'), 'localhost')).toBe(
      'https://player.twitch.tv/?channel=kamet0&parent=localhost&muted=true',
    );
  });

  it('embeds a Twitch VOD by video id', () => {
    expect(playerUrl(stream('TWITCH', 'VOD', '123'), 'localhost')).toContain('video=123');
  });

  it('embeds a Kick live channel', () => {
    expect(playerUrl(stream('KICK', 'LIVE', 'xqc'), 'localhost')).toBe('https://player.kick.com/xqc?muted=true');
  });

  it('has no player for a Kick VOD', () => {
    expect(playerUrl(stream('KICK', 'VOD', 'abc'), 'localhost')).toBeNull();
  });

  it('escapes the id so it cannot break out of the URL', () => {
    expect(playerUrl(stream('YOUTUBE', 'VOD', 'a/../b?x'), 'localhost')).toBe(
      'https://www.youtube.com/embed/a%2F..%2Fb%3Fx',
    );
  });
});

describe('platformUrl', () => {
  it('links to the channel page of a live stream', () => {
    expect(platformUrl(stream('KICK', 'LIVE', 'xqc'))).toBe('https://kick.com/xqc');
    expect(platformUrl(stream('TWITCH', 'LIVE', 'kamet0'))).toBe('https://www.twitch.tv/kamet0');
  });
});

describe('thumbnailUrl', () => {
  it('uses the public Twitch live preview and the YouTube thumbnail', () => {
    expect(thumbnailUrl(stream('TWITCH', 'LIVE', 'kamet0'))).toBe(
      'https://static-cdn.jtvnw.net/previews-ttv/live_user_kamet0-440x248.jpg',
    );
    expect(thumbnailUrl(stream('YOUTUBE', 'VOD', 'dQw4w9WgXcQ'))).toBe('https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg');
  });

  it('has none for Kick and Twitch videos', () => {
    expect(thumbnailUrl(stream('KICK', 'LIVE', 'xqc'))).toBeNull();
    expect(thumbnailUrl(stream('TWITCH', 'VOD', '123'))).toBeNull();
  });
});
