import { Component, DestroyRef, ElementRef, OnInit, computed, inject, input, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { DecimalPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { Clip, Highlight, HypeResult, Stream, VideoFile, MomentAction, Tuning } from '../../core/api/models';
import { ClipsApi } from '../../core/api/clips-api';
import { formatTime, fromLocalInput, toLocalInput } from '../../core/time/time';
import { StreamsApi, errorMessage } from '../../core/api/streams-api';
import { AuthService } from '../../core/auth/auth.service';
import { HttpErrorResponse } from '@angular/common/http';
import { HypeLive } from '../../core/api/hype-live';
import { ServerFeatures } from '../../core/server-features';
import { ClipRecorder, Recording } from '../../core/recorder/clip-recorder';
import { BIG_SCORE, clipsMoment } from '../../core/recorder/moment-action';
import { RecordedMoment } from '../../core/recorder/rolling-recorder';
import { platformUrl, playerUrl } from '../../core/player-url';
import { HypeChart } from '../../shared/hype-chart/hype-chart';
import { PageHeader } from '../../layout/page-header';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { ToastService } from '../../shared/feedback/toast.service';
import { LucideAngularModule } from 'lucide-angular';
import { HYPE_LEVEL_LABEL, hypeLevel } from '../../core/hype/hype-level';
import { timeAgo } from '../../core/time/time';
import { EmptyState } from '../../shared/ui/empty-state';
import { HypeScore } from '../../shared/ui/hype-score';
import { HypeWaveform } from '../../shared/fx/hype-waveform';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';

/** Points kept on the chart: 120 x 5 s = the last 10 minutes. */
const MAX_POINTS = 120;

type FeedState = 'connecting' | 'connected' | 'reconnecting';

/** Same as the backend (ClipService). */
const CLIP_NOW_SECONDS = 30;

/**
 * One stream: player, start/stop monitoring, live hype chart, highlights,
 * and cutting highlights out of the user's own recording of the stream.
 */
@Component({
  selector: 'app-stream-dashboard',
  imports: [RouterLink, HypeChart, FormsModule, DecimalPipe, DatePipe, LucideAngularModule, EmptyState, HypeScore, PlatformBadge, HypeWaveform],
  templateUrl: './stream-dashboard.html',
  styleUrl: './stream-dashboard.scss',
})
export class StreamDashboard implements OnInit {
  /** From the URL /streams/:id (router input binding). */
  readonly id = input.required<string>();

  private readonly api = inject(StreamsApi);
  private readonly live = inject(HypeLive);
  private readonly sanitizer = inject(DomSanitizer);
  private readonly destroyRef = inject(DestroyRef);
  private readonly clipsApi = inject(ClipsApi);
  private readonly router = inject(Router);
  private readonly header = inject(PageHeader);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly auth = inject(AuthService);
  private readonly recorder = inject(ClipRecorder);

  protected readonly stream = signal<Stream | null>(null);
  protected readonly monitoring = signal(false);
  protected readonly busy = signal(false);
  protected readonly highlights = signal<Highlight[]>([]);
  protected readonly points = signal<HypeResult[]>([]);
  protected readonly feed = signal<FeedState>('connecting');
  protected readonly error = signal<string | null>(null);

  /** Clips of this stream's highlights, by highlight id (the most recent one wins). */
  protected readonly clips = signal<Record<string, Clip>>({});
  protected readonly clipping = signal<string | null>(null); // highlight id being requested
  protected readonly openClip = signal<string | null>(null); // highlight whose clip player is open

  // clip recorder: films the tab, each highlight becomes a clip
  private readonly playerBox = viewChild<ElementRef<HTMLElement>>('playerBox');
  protected readonly canRecord = this.recorder.supported;
  protected readonly recording = signal<Recording | null>(null);
  protected readonly recordedClips = signal(0); // since the recording started
  /** Highlights whose last seconds are still being filmed or sent. */
  protected readonly saving = signal<string[]>([]);

  protected readonly features = inject(ServerFeatures);
  /** The score this stream needs, learned from the thumbs. */
  protected readonly tuning = signal<Tuning | null>(null);
  protected readonly clippingNow = signal(false);
  protected readonly momentActions: { value: MomentAction; label: string; hint: string }[] = [
    { value: 'VIDEO', label: 'Make a video', hint: 'The clip and its vertical version' },
    { value: 'BIG', label: 'Only big moments', hint: `The same, from a score of ${BIG_SCORE}` },
    { value: 'SAVE', label: "Save it, I'll pick", hint: 'The clip only. Find it under To pick, in Clips' },
    { value: 'NONE', label: "Don't clip", hint: 'The moment is only listed' },
  ];

  // recording form
  protected readonly videos = signal<VideoFile[]>([]);
  protected readonly editingRecording = signal(false);
  protected recordingVideo = '';
  protected recordingStart = '';

  protected readonly latest = computed(() => this.points().at(-1) ?? null);
  /** Time of the newest live highlight: the waveform flashes when it changes. */
  protected readonly lastHighlightAt = computed(() => {
    const points = this.points();
    for (let i = points.length - 1; i >= 0; i--) if (points[i].highlight) return points[i].at;
    return null;
  });
  /** A YouTube "watch?v=" link is stored as VOD but may be live: let the backend check. */
  protected readonly canMonitor = computed(() => {
    const stream = this.stream();
    return stream?.sourceType === 'LIVE' || stream?.platform === 'YOUTUBE';
  });
  protected readonly formatTime = formatTime;
  protected readonly timeAgo = timeAgo;
  protected readonly icons = Icons;

  /** Hype level of the last point: drives the color of the live meter. */
  protected readonly level = computed(() => {
    const now = this.latest();
    return now ? hypeLevel(now.score) : null;
  });
  protected readonly levelLabel = computed(() => {
    const level = this.level();
    return level ? HYPE_LEVEL_LABEL[level] : 'Waiting';
  });
  protected readonly bestScore = computed(() => {
    const list = this.highlights().filter((h) => !h.manual);
    return list.length ? Math.max(...list.map((h) => h.hypeScore)) : null;
  });
  /** Last scores, drawn as an equalizer behind the big number. */
  protected readonly strip = computed(() => this.points().slice(-36));
  protected readonly levelOf = hypeLevel;
  /** One entry per highlight burst on screen (15 shards each, removed after the animation). */
  protected readonly bursts = signal<number[]>([]);
  protected readonly shards = Array.from({ length: 15 }, (_, i) => i);
  private burstId = 0;

  /** Peak of what is on the chart (last 10 minutes). */
  protected readonly peak = computed(() => {
    const points = this.points();
    return points.length ? Math.max(...points.map((p) => p.score)) : null;
  });

  private clipPoll: ReturnType<typeof setTimeout> | undefined;

  /** The player iframe URL, marked as trusted: it is built only from our own platform templates. */
  protected readonly player = computed<SafeResourceUrl | null>(() => {
    const stream = this.stream();
    const url = stream ? playerUrl(stream, location.hostname) : null;
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null;
  });
  protected readonly link = computed(() => {
    const stream = this.stream();
    return stream ? platformUrl(stream) : null;
  });

  ngOnInit(): void {
    const id = this.id();
    this.api.get(id).subscribe({
      next: (stream) => {
        this.stream.set(stream);
        this.header.set(stream.title ?? stream.externalId); // top bar: channel name instead of "Stream"
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
    this.api.monitoringStatus(id).subscribe((status) => this.monitoring.set(status.active));
    this.loadHighlights();
    this.loadClips();
    this.loadTuning();
    this.destroyRef.onDestroy(() => {
      clearTimeout(this.clipPoll);
      if (this.recording()) {
        this.stopRecording();
        this.toast.info('Recording stopped: it needs the stream page to stay open.');
      }
    });

    // Live feed: closed automatically when the user leaves the page.
    this.live
      .connect(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((event) => {
        if (event.type === 'hype') {
          this.feed.set('connected');
          this.points.update((points) => [...points, event.result].slice(-MAX_POINTS));
          if (event.result.highlight) {
            this.saveMoment(event.result.score); // first: nothing else may delay it
            this.toast.success(`New highlight: hype ${event.result.score}/100`);
            this.celebrate();
            this.loadHighlights(); // the backend saved it before pushing the event
            this.expectClips();
          }
        } else {
          this.feed.set(event.type);
        }
      });
  }

  protected toggleMonitoring(): void {
    const id = this.id();
    this.busy.set(true);
    this.error.set(null);
    const call = this.monitoring() ? this.api.stopMonitoring(id) : this.api.startMonitoring(id);
    call.subscribe({
      next: (status) => {
        this.monitoring.set(status.active);
        this.busy.set(false);
        if (status.active) {
          this.auth.refresh().subscribe(); // one free try fewer: the sidebar count follows
          this.toast.success('Watching the chat: the hype score updates every 5 seconds.');
        } else {
          this.toast.info('Stopped watching the chat.');
        }
      },
      error: (err: unknown) => {
        this.busy.set(false);
        if (err instanceof HttpErrorResponse && err.status === 402) {
          // the 3 free tries are used and there is no plan
          void this.router.navigate(['/pricing'], { queryParams: { reason: 'tries' } });
          return;
        }
        this.error.set(errorMessage(err));
      },
    });
  }

  protected async deleteStream(): Promise<void> {
    const stream = this.stream();
    const name = stream?.title ?? stream?.externalId;
    if (
      !stream ||
      !(await this.confirm.ask({
        title: `Delete ${name}?`,
        message: 'Its highlights are deleted too. Clips already cut stay in the Clips page.',
        confirmLabel: 'Delete stream',
        danger: true,
      }))
    ) {
      return;
    }
    this.api.delete(stream.id).subscribe({
      next: () => {
        this.toast.success(`${name} deleted.`);
        this.router.navigate(['/app/streams']);
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  // ---------- clip recorder ----------

  /** Films the tab the user picks, and watches the chat too: without it there is no highlight to save. */
  protected async startRecording(): Promise<void> {
    this.error.set(null);
    let recording: Recording;
    try {
      recording = await this.recorder.start(this.playerBox()?.nativeElement ?? null, () => {
        this.recording.set(null);
        this.toast.info('Recording stopped.');
      });
    } catch (err) {
      // NotAllowedError = the user closed the browser's question: nothing to say
      if (!(err instanceof DOMException && err.name === 'NotAllowedError')) {
        this.error.set('The browser could not record this tab. Try again with Chrome or Edge on a computer.');
      }
      return;
    }
    if (this.destroyRef.destroyed) {
      recording.stop(); // the user left the page while the browser was asking
      return;
    }
    this.recordedClips.set(0);
    this.recording.set(recording);
    if (!this.monitoring()) this.toggleMonitoring();
  }

  protected stopRecording(): void {
    this.recording()?.stop();
    this.recording.set(null);
  }

  /** A highlight was just detected: send what was filmed around it, if the user wants a clip of it. */
  private saveMoment(score: number): void {
    const recording = this.recording();
    if (!recording || !clipsMoment(this.stream()?.momentAction ?? 'VIDEO', score)) return;
    const filmed = recording.save(performance.now());
    this.api.highlights(this.id()).subscribe({
      next: (highlights) => {
        const highlight = highlights.filter((h) => !h.manual).at(-1); // the newest: the backend saved it before telling us
        if (highlight) void this.sendMoment(highlight.id, filmed);
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  private async sendMoment(highlightId: string, filmed: Promise<RecordedMoment | null>): Promise<void> {
    this.saving.update((ids) => [...ids, highlightId]);
    const done = () => this.saving.update((ids) => ids.filter((id) => id !== highlightId));
    const moment = await filmed;
    if (!moment) return done();
    this.clipsApi.clipRecording(highlightId, moment).subscribe({
      next: (clip) => {
        done();
        this.recordedClips.update((n) => n + 1);
        this.clips.update((clips) => ({ ...clips, [highlightId]: clip }));
        if (!this.destroyRef.destroyed) this.scheduleClipPoll();
        this.toast.success('Moment recorded: the clip is being cut.');
      },
      error: (err: unknown) => {
        done();
        this.error.set(`This moment could not be saved. ${errorMessage(err)}`);
      },
    });
  }

  // ---------- clip now, and what happens by itself ----------

  /** The last 30 seconds, because the user says so. */
  protected clipNow(): void {
    if (this.clippingNow()) return;
    const filmed = this.recording()?.save(performance.now(), CLIP_NOW_SECONDS, 0); // first: the click is the end of the clip
    this.clippingNow.set(true);
    this.error.set(null);
    this.api.clipNow(this.id(), !!filmed).subscribe({
      next: (highlight) => {
        setTimeout(() => this.clippingNow.set(false), 3000); // a double click is one moment
        this.highlights.update((list) => [...list, highlight]);
        if (filmed) {
          void this.sendMoment(highlight.id, filmed);
        } else {
          this.toast.success('Got it. The clip arrives in about 30 seconds.');
        }
        this.expectClips();
      },
      error: (err: unknown) => {
        this.clippingNow.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }

  /** Pressing the same thumb again takes the opinion back. */
  protected rate(highlight: Highlight, good: boolean): void {
    this.api.rate(highlight.id, highlight.good === good ? null : good).subscribe({
      next: (rated) => {
        this.highlights.update((list) => list.map((h) => (h.id === rated.id ? rated : h)));
        this.loadTuning();
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  private loadTuning(): void {
    this.api.tuning(this.id()).subscribe({ next: (t) => this.tuning.set(t), error: () => undefined });
  }

  protected setMomentAction(action: MomentAction): void {
    const before = this.stream()?.momentAction;
    const show = (momentAction = action) => this.stream.update((s) => (s ? { ...s, momentAction } : s));
    show(); // at once: a highlight may arrive before the answer
    this.api.setMomentAction(this.id(), action).subscribe({
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        show(before); // back to the saved choice
      },
    });
  }

  /** Clips made by the backend alone: the Twitch link after a few seconds, the OBS cut after about 25. */
  private expectClips(): void {
    setTimeout(() => this.loadHighlights(), 4000);
    if (this.stream()?.obsAutoClip) {
      setTimeout(() => {
        this.api.get(this.id()).subscribe((s) => this.stream.set(s)); // with the recording it linked by itself
        this.loadClips();
      }, 30_000);
    }
  }

  // ---------- recording ----------

  protected editRecording(): void {
    const stream = this.stream();
    this.clipsApi.videos().subscribe({
      next: (videos) => {
        this.videos.set(videos);
        this.recordingVideo = stream?.recordingVideo ?? videos[0]?.name ?? '';
        this.recordingStart = stream?.recordingStartedAt ? toLocalInput(stream.recordingStartedAt) : '';
        this.guessStart();
        this.editingRecording.set(true);
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  /** When the file name comes from OBS ("2026-12-16 19-00-00.mkv"), fill the start time from it. */
  protected guessStart(): void {
    const video = this.videos().find((v) => v.name === this.recordingVideo);
    if (video?.recordedAt) {
      this.recordingStart = toLocalInput(video.recordedAt);
    }
  }

  protected saveRecording(): void {
    const startedAt = fromLocalInput(this.recordingStart);
    if (!this.recordingVideo || !startedAt) {
      this.error.set('Choose the video and the exact time the recording started.');
      return;
    }
    this.api.attachRecording(this.id(), this.recordingVideo, startedAt).subscribe({
      next: (stream) => {
        this.stream.set(stream);
        this.editingRecording.set(false);
        this.error.set(null);
        this.toast.success('Recording linked: you can now cut highlights out of it.');
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  /** Auto-clip from OBS: each highlight is cut from the recording OBS is writing, about 25 s after it happens. */
  protected setObsAutoClip(enabled: boolean): void {
    this.api.setObsAutoClip(this.id(), enabled).subscribe({
      next: (stream) => {
        this.stream.set(stream);
        if (enabled) {
          this.toast.success('Auto-clip on: each highlight is cut from your OBS recording about 25 s after it happens.');
        } else {
          this.toast.info('Auto-clip from OBS turned off.');
        }
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  protected removeRecording(): void {
    this.api.detachRecording(this.id()).subscribe({
      next: (stream) => {
        this.stream.set(stream);
        this.toast.info('Recording unlinked.');
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  // ---------- highlight clips ----------

  protected clipHighlight(highlight: Highlight): void {
    this.clipping.set(highlight.id);
    this.error.set(null);
    this.clipsApi.clipHighlight(highlight.id).subscribe({
      next: (clip) => {
        this.clipping.set(null);
        this.clips.update((clips) => ({ ...clips, [highlight.id]: clip }));
        this.openClip.set(highlight.id);
        this.scheduleClipPoll();
        this.toast.info('Cutting the clip with FFmpeg…');
      },
      error: (err: unknown) => {
        this.clipping.set(null);
        this.error.set(errorMessage(err));
      },
    });
  }

  protected toggleClip(highlightId: string): void {
    this.openClip.update((open) => (open === highlightId ? null : highlightId));
  }

  /** "x3.2": how many times more messages than usual. */
  protected ratio(highlight: Highlight): number {
    return highlight.messages / Math.max(highlight.avgMessages, 1);
  }

  private loadHighlights(): void {
    this.api.highlights(this.id()).subscribe({
      next: (highlights) => this.highlights.set([...highlights].reverse()), // newest first
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  private loadClips(): void {
    this.clipsApi.listForStream(this.id()).subscribe({
      next: (list) => {
        const byHighlight: Record<string, Clip> = {};
        for (const clip of [...list].reverse()) {
          // oldest first, so the most recent clip of a highlight overwrites older ones
          if (clip.highlightId) {
            byHighlight[clip.highlightId] = clip;
          }
        }
        this.clips.set(byHighlight);
        this.scheduleClipPoll();
      },
      error: () => this.clips.set({}),
    });
  }

  /** While a clip is being cut, ask again every second. */
  private scheduleClipPoll(): void {
    clearTimeout(this.clipPoll);
    const working = Object.values(this.clips()).some((c) => c.status === 'PENDING' || c.status === 'PROCESSING');
    if (working) {
      this.clipPoll = setTimeout(() => this.loadClips(), 1000);
    }
  }

  /** Shards burst out of the meter for a new highlight (skipped when the user asks for reduced motion). */
  private celebrate(): void {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const id = ++this.burstId;
    this.bursts.update((list) => [...list, id]);
    setTimeout(() => this.bursts.update((list) => list.filter((b) => b !== id)), 1200);
  }
}
