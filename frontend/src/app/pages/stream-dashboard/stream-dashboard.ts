import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { DecimalPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { Highlight, HypeResult, Stream } from '../../core/api/models';
import { StreamsApi, errorMessage } from '../../core/api/streams-api';
import { HypeLive } from '../../core/api/hype-live';
import { platformUrl, playerUrl } from '../../core/player-url';
import { HypeChart } from '../../shared/hype-chart/hype-chart';

/** Points kept on the chart: 120 x 5 s = the last 10 minutes. */
const MAX_POINTS = 120;

type FeedState = 'connecting' | 'connected' | 'reconnecting';

/** One stream: player, start/stop monitoring, live hype chart and highlights. */
@Component({
  selector: 'app-stream-dashboard',
  imports: [HypeChart, RouterLink, DecimalPipe, DatePipe],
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

  protected readonly stream = signal<Stream | null>(null);
  protected readonly monitoring = signal(false);
  protected readonly busy = signal(false);
  protected readonly highlights = signal<Highlight[]>([]);
  protected readonly points = signal<HypeResult[]>([]);
  protected readonly feed = signal<FeedState>('connecting');
  protected readonly error = signal<string | null>(null);

  protected readonly latest = computed(() => this.points().at(-1) ?? null);
  protected readonly canMonitor = computed(() => this.stream()?.sourceType === 'LIVE');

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
      next: (stream) => this.stream.set(stream),
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
    this.api.monitoringStatus(id).subscribe((status) => this.monitoring.set(status.active));
    this.loadHighlights();

    // Live feed: closed automatically when the user leaves the page.
    this.live
      .connect(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((event) => {
        if (event.type === 'hype') {
          this.feed.set('connected');
          this.points.update((points) => [...points, event.result].slice(-MAX_POINTS));
          if (event.result.highlight) {
            this.loadHighlights(); // the backend saved it before pushing the event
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
      },
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        this.busy.set(false);
      },
    });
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
}
