/** Shapes of the JSON returned by the HYPECUT backend (mirrors the Java records). */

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
}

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
}

export type ClipStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED';

export interface Clip {
  id: string;
  sourceVideo: string;
  startSeconds: number;
  durationSeconds: number;
  status: ClipStatus;
  error: string | null;
  createdAt: string;
  /** Set only when READY: where to play / download the MP4. */
  fileUrl: string | null;
}
