/** Shapes of the JSON returned by the HYPECLUTCH backend (mirrors the Java records). */

export type Platform = 'TWITCH' | 'YOUTUBE' | 'KICK';
export type SourceType = 'LIVE' | 'VOD';

export interface Stream {
  id: string;
  platform: Platform;
  sourceType: SourceType;
  externalId: string;
  title: string | null;
  createdAt: string;
  updatedAt: string;
  /** The user's own recording of this stream (file of the videos folder), to cut highlights from. */
  recordingVideo: string | null;
  recordingStartedAt: string | null;
  /** Each highlight is cut automatically from the recording OBS is writing (the user's own stream). */
  obsAutoClip: boolean;
  momentAction: MomentAction;
}

/** What to do by itself when the chat explodes: clip + vertical, only the big ones, clip only, nothing. */
export type MomentAction = 'VIDEO' | 'BIG' | 'SAVE' | 'NONE';

/** Spring's PagedModel JSON. */
export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

export interface Highlight {
  id: string;
  streamId: string;
  detectedAt: string;
  hypeScore: number;
  messages: number;
  avgMessages: number;
  uniqueChatters: number;
  avgChatters: number;
  /** Official Twitch clip created automatically (Twitch account connected). */
  twitchClipUrl: string | null;
  twitchClipError: string | null;
  /** Marked by the user with "Clip now": the score means nothing. */
  manual: boolean;
  /** People who laughed or were amazed, and people who asked for a clip, when the moment was detected. */
  reactions: number;
  clipCalls: number;
  /** Thumbs up (true), thumbs down (false), or not rated. */
  good: boolean | null;
}

/** One 5-second verdict, pushed live by the backend. */
export interface HypeResult {
  streamId: string;
  channel: string;
  at: string;
  score: number;
  messages: number;
  avgMessages: number;
  uniqueChatters: number;
  avgChatters: number;
  warmingUp: boolean;
  highlight: boolean;
}

export interface MonitoringStatus {
  active: boolean;
}

/** RFC 9457 error body returned by the backend for 4xx/5xx. */
export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

/** A video of the backend's videos folder (the only ones that can be clipped). */
export interface VideoFile {
  name: string;
  sizeBytes: number;
  /** Recording start guessed from an OBS-style file name ("2026-12-16 19-00-00.mkv"), else null. */
  recordedAt: string | null;
}

export type ClipStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED';

export interface Clip {
  id: string;
  /** The highlight this clip was cut for, null for a clip made by hand. */
  highlightId: string | null;
  sourceVideo: string;
  startSeconds: number;
  durationSeconds: number;
  status: ClipStatus;
  error: string | null;
  createdAt: string;
  /** Set only when READY: where to play / download the MP4. */
  fileUrl: string | null;
}

/** How a wide picture becomes a vertical one. Positions are fractions of the picture (0 to 1). */
export interface VerticalLayout {
  /** CROP = one window of the picture; FACECAM = the camera on top, the game below. */
  mode: 'CROP' | 'FACECAM';
  /** Where the game window sits: 0 = far left, 1 = far right. */
  cropX: number;
  camX: number;
  camY: number;
  camWidth: number;
}

/** A few words shown on the video, from start to end (seconds in the clip). */
export interface CaptionLine {
  start: number;
  end: number;
  text: string;
  /** When each word starts to be said; missing when it was not measured. */
  words?: number[];
}

/** How the captions look (CaptionLook on the backend). */
export interface CaptionLook {
  style: 'POP' | 'BOX' | 'CLASSIC';
  color: 'GREEN' | 'YELLOW' | 'RED' | 'BLUE' | 'VIOLET';
  position: 'TOP' | 'MIDDLE' | 'BOTTOM';
}

/** The 9:16 version of a clip (GET /api/clips/{id}/vertical). */
export interface VerticalClip {
  clipId: string;
  /** null = never made (clips older than this feature). */
  status: ClipStatus | null;
  error: string | null;
  /** Why there are no captions, if that is the case. */
  note: string | null;
  layout: VerticalLayout;
  hook: string | null;
  captionsOn: boolean;
  /** null = the speech was not written down yet. */
  lines: CaptionLine[] | null;
  fileUrl: string | null;
  /** The clip comes from a channel: its layout can be kept for the next ones. */
  channel: boolean;
  /** The part of the clip that is kept, in seconds of the clip; trimEnd null = until its end. */
  trimStart: number;
  trimEnd: number | null;
  look: CaptionLook;
}

export interface VerticalRequest {
  layout: VerticalLayout;
  hook: string | null;
  captionsOn: boolean;
  lines: CaptionLine[] | null;
  forChannel: boolean;
  trimStart: number;
  trimEnd: number | null;
  look: CaptionLook;
  /** Write the captions again from the speech: the corrections are lost. */
  listenAgain: boolean;
}

export interface TwitchStatus {
  /** TWITCH_CLIENT_ID / SECRET are set in .env. */
  configured: boolean;
  connected: boolean;
  login: string | null;
  autoClip: boolean;
}

/** What is set up on this machine (GET /api/integrations). */
export interface Integrations {
  twitchChat: boolean;
  twitchClips: TwitchStatus;
  kickChat: boolean;
  youtubeChat: boolean;
  ffmpeg: boolean;
  /** True on the user's own computer: recordings are read from its videos folder. */
  localVideos: boolean;
  /** Clips are deleted after this many days, 0 = never. */
  keepClipsDays: number;
}

/** The score a moment needs on one stream, learned from the thumbs (GET /api/streams/{id}/tuning). */
export interface Tuning {
  score: number;
  ratings: number;
}

export type PublishPlatform = 'YOUTUBE' | 'TIKTOK';
export type PublishPrivacy = 'PRIVATE' | 'UNLISTED' | 'PUBLIC';

export interface PublishAccount {
  platform: PublishPlatform;
  /** The server has the keys of this platform. */
  configured: boolean;
  connected: boolean;
}

/** A vertical video sent, or being sent, to a platform. */
export interface Publication {
  id: string;
  platform: PublishPlatform;
  status: 'PENDING' | 'SENDING' | 'DONE' | 'FAILED';
  url: string | null;
  message: string | null;
  createdAt: string;
}

/** A paid plan (GET /api/billing/plans). Prices in US dollars. */
export type PlanId = 'MONTHLY' | 'QUARTERLY' | 'YEARLY';

export interface PlanOffer {
  id: PlanId;
  label: string;
  priceUsd: number;
  period: string;
  limitedOffer: boolean;
  /** false until the payment keys are set on the server */
  available: boolean;
}

/** The logged-in account (GET /api/auth/me). */
export interface Me {
  id: string;
  email: string;
  pro: boolean;
  plan: PlanId | null;
  subscriptionStatus: string | null;
  renewsAt: string | null;
  endsAt: string | null;
  freeTriesLeft: number;
  manageUrl: string | null;
}
