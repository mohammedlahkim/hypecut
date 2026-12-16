import { Stream } from './api/models';

/**
 * URL of the platform's official embeddable player for a stream, or null when there is none.
 * Twitch requires a "parent" parameter equal to the domain of the page hosting the player.
 */
export function playerUrl(stream: Stream, hostname: string): string | null {
  const id = encodeURIComponent(stream.externalId);
  switch (stream.platform) {
    case 'TWITCH':
      return stream.sourceType === 'LIVE'
        ? `https://player.twitch.tv/?channel=${id}&parent=${hostname}&muted=true`
        : `https://player.twitch.tv/?video=${id}&parent=${hostname}&autoplay=false`;
    case 'YOUTUBE':
      return `https://www.youtube.com/embed/${id}`;
    case 'KICK':
      return stream.sourceType === 'LIVE' ? `https://player.kick.com/${id}?muted=true` : null;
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
