import { Stream } from './api/models';

/**
 * URL of the platform's official embeddable player for a stream, or null when there is none.
 * Twitch requires a "parent" parameter equal to the domain of the page hosting the player.
 */
export function playerUrl(
  stream: Pick<Stream, 'platform' | 'sourceType' | 'externalId'>,
  hostname: string,
  { muted = true, autoplay = false } = {},
): string | null {
  const id = encodeURIComponent(stream.externalId);
  switch (stream.platform) {
    case 'TWITCH':
      return stream.sourceType === 'LIVE'
        ? `https://player.twitch.tv/?channel=${id}&parent=${hostname}&muted=${muted}`
        : `https://player.twitch.tv/?video=${id}&parent=${hostname}&autoplay=false`;
    case 'YOUTUBE':
      return `https://www.youtube.com/embed/${id}` + (autoplay ? `?autoplay=1&mute=${muted ? 1 : 0}` : '');
    case 'KICK':
      return stream.sourceType === 'LIVE' ? `https://player.kick.com/${id}?muted=${muted}` : null;
  }
}

/** Link to the stream on its platform. */
export function platformUrl(stream: Stream): string {
  const id = encodeURIComponent(stream.externalId);
  switch (stream.platform) {
    case 'TWITCH':
      return stream.sourceType === 'LIVE' ? `https://www.twitch.tv/${id}` : `https://www.twitch.tv/videos/${id}`;
    case 'YOUTUBE':
      return `https://www.youtube.com/watch?v=${id}`;
    case 'KICK':
      return stream.sourceType === 'LIVE' ? `https://kick.com/${id}` : `https://kick.com/video/${id}`;
  }
}

/**
 * Public preview image of a stream, or null when the platform offers none without an API key.
 * Twitch: live preview (Twitch shows its own "offline" image when the channel is not live). YouTube: video thumbnail.
 */
export function thumbnailUrl(stream: Stream): string | null {
  const id = encodeURIComponent(stream.externalId);
  switch (stream.platform) {
    case 'TWITCH':
      return stream.sourceType === 'LIVE' ? `https://static-cdn.jtvnw.net/previews-ttv/live_user_${id}-440x248.jpg` : null;
    case 'YOUTUBE':
      return `https://i.ytimg.com/vi/${id}/hqdefault.jpg`;
    case 'KICK':
      return null;
  }
}
