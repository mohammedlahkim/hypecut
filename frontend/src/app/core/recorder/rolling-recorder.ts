/** Same window as the clips cut from a recording (ClipService on the backend). */
export const SECONDS_BEFORE = 25;
export const SECONDS_AFTER = 5;

/** A new recording starts every 40 s and lives 80 s, so one always holds at least the last 40 s. */
const NEW_EVERY_MS = 40_000;
const LIVES_MS = 80_000;
/** The browser hands over what it recorded every second. */
const CHUNK_MS = 1000;
/** H.264 first: most computers encode it in hardware, so recording stays light. */
const TYPES = ['video/webm;codecs=h264,opus', 'video/webm;codecs=vp8,opus', 'video/webm'];

/** A short video around a moment, and where the clip is inside it. */
export interface RecordedMoment {
  video: Blob;
  startSeconds: number;
  durationSeconds: number;
}

interface Segment {
  recorder: MediaRecorder;
  startedAt: number;
  chunks: Blob[];
  waiting: { until: number; finish: () => void }[];
}

/**
 * Records a stream without end but only remembers the last minute or so.
 *
 * A WebM video can only be played from its very beginning, so old seconds cannot simply be dropped from it. Instead two
 * recordings overlap: when the older one gets too long it is thrown away and the next one takes over.
 *
 * Everything is driven by the recorder's own events, not by timers: browsers slow the timers of a tab in the background.
 */
export class RollingRecorder {
  private segments: Segment[] = [];
  private stopped = false;

  constructor(private readonly stream: MediaStream) {
    this.startSegment();
  }

  /**
   * The moment around `at` (25 s before, 5 s after, unless told otherwise): answers once its end is recorded.
   * Shorter when the recording started or stopped in between; null when there is nothing to give.
   */
  save(at = performance.now(), before = SECONDS_BEFORE, after = SECONDS_AFTER): Promise<RecordedMoment | null> {
    const from = at - before * 1000;
    const until = at + after * 1000;
    // the newest recording that holds the whole moment (less to send), else the oldest one
    const segment = [...this.segments].reverse().find((s) => s.startedAt <= from) ?? this.segments[0];
    if (this.stopped || !segment) return Promise.resolve(null);

    return new Promise((resolve) => {
      const finish = () => {
        const start = Math.max(from, segment.startedAt);
        const end = Math.min(until, performance.now());
        resolve(
          end - start < 1000
            ? null
            : {
                video: new Blob(segment.chunks, { type: 'video/webm' }),
                startSeconds: (start - segment.startedAt) / 1000,
                durationSeconds: (end - start) / 1000,
              },
        );
      };
      segment.waiting.push({ until, finish });
    });
  }

  stop(): void {
    if (this.stopped) return;
    this.stopped = true;
    for (const segment of this.segments) this.end(segment);
    this.segments = [];
  }

  private startSegment(): void {
    const mimeType = TYPES.find((type) => MediaRecorder.isTypeSupported(type));
    const recorder = new MediaRecorder(this.stream, { mimeType, videoBitsPerSecond: 6_000_000, audioBitsPerSecond: 128_000 });
    const segment: Segment = { recorder, startedAt: performance.now(), chunks: [], waiting: [] };
    recorder.addEventListener('start', () => (segment.startedAt = performance.now()));
    recorder.addEventListener('dataavailable', (event) => {
      segment.chunks.push(event.data);
      this.finishWaiting(segment, performance.now());
      this.rotate();
    });
    recorder.addEventListener('stop', () => {
      this.finishWaiting(segment, Infinity);
      segment.chunks = []; // free the memory now
    });
    this.segments.push(segment);
    recorder.start(CHUNK_MS);
  }

  private finishWaiting(segment: Segment, now: number): void {
    const done = segment.waiting.filter((w) => w.until <= now);
    segment.waiting = segment.waiting.filter((w) => w.until > now);
    for (const w of done) w.finish();
  }

  private rotate(): void {
    if (this.stopped) return;
    const now = performance.now();
    const age = (s: Segment) => now - s.startedAt;
    if (age(this.segments[this.segments.length - 1]) >= NEW_EVERY_MS) this.startSegment();
    const old = this.segments.filter((s) => age(s) >= LIVES_MS);
    this.segments = this.segments.filter((s) => !old.includes(s));
    for (const segment of old) this.end(segment);
  }

  private end(segment: Segment): void {
    if (segment.recorder.state !== 'inactive') segment.recorder.stop();
  }
}
