import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { StreamsApi, errorMessage } from '../../core/api/streams-api';
import { dailyActivity } from '../../core/overview/activity';
import { OverviewData, OverviewDataService } from '../../core/overview/overview-data';
import { timeAgo } from '../../core/time/time';
import { detectPlatform } from '../../layout/analyze-dialog';
import { ToastService } from '../../shared/feedback/toast.service';
import { HypePeaksChart } from '../../shared/hype-peaks-chart/hype-peaks-chart';
import { EmptyState } from '../../shared/ui/empty-state';
import { HypeScore } from '../../shared/ui/hype-score';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';
import { StatCard } from '../../shared/ui/stat-card';
import { StreamCard } from '../../shared/ui/stream-card';

/** Home page: what HYPECUT does, the numbers, recent streams, hype activity and the latest moments. */
@Component({
  selector: 'app-overview',
  imports: [
    FormsModule,
    RouterLink,
    DecimalPipe,
    LucideAngularModule,
    StatCard,
    EmptyState,
    HypeScore,
    PlatformBadge,
    StreamCard,
    HypePeaksChart,
  ],
  templateUrl: './overview.html',
  styleUrl: './overview.scss',
})
export class Overview {
  private readonly data = inject(OverviewDataService);
  private readonly streamsApi = inject(StreamsApi);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  protected readonly icons = Icons;
  protected readonly timeAgo = timeAgo;

  protected readonly overview = signal<OverviewData | null>(null); // null = loading
  protected readonly loadError = signal<string | null>(null);

  // hero form
  protected readonly url = signal('');
  protected readonly platform = computed(() => detectPlatform(this.url()));
  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);

  protected readonly greeting = (() => {
    const h = new Date().getHours();
    return h < 5 ? 'Good night' : h < 12 ? 'Good morning' : h < 18 ? 'Good afternoon' : 'Good evening';
  })();

  // ---- numbers (all null while loading → skeletons) ----
  protected readonly streamCount = computed(() => this.overview()?.streams.length ?? null);
  protected readonly watchingCount = computed(() => this.overview()?.streams.filter((s) => s.watching).length ?? null);
  protected readonly highlightCount = computed(() => this.overview()?.moments.length ?? null);
  protected readonly readyClips = computed(() => this.overview()?.clips.filter((c) => c.status === 'READY').length ?? null);
  protected readonly bestScore = computed(() => {
    const moments = this.overview()?.moments ?? [];
    return moments.length ? Math.max(...moments.map((m) => m.highlight.hypeScore)) : null;
  });
  protected readonly cuttingClips = computed(
    () => this.overview()?.clips.filter((c) => c.status === 'PENDING' || c.status === 'PROCESSING').length ?? 0,
  );

  // ---- lists ----
  /** Watched streams first, then the most recent. */
  protected readonly recentStreams = computed(() =>
    [...(this.overview()?.streams ?? [])]
      .sort((a, b) => Number(b.watching) - Number(a.watching) || b.stream.createdAt.localeCompare(a.stream.createdAt))
      .slice(0, 6),
  );
  protected readonly recentMoments = computed(() => (this.overview()?.moments ?? []).slice(0, 6));
  protected readonly activity = computed(() => dailyActivity((this.overview()?.moments ?? []).map((m) => m.highlight), 7));
  protected readonly activityTotal = computed(() => this.activity().reduce((sum, d) => sum + d.highlights, 0));

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loadError.set(null);
    this.data.load().subscribe({
      next: (data) => this.overview.set(data),
      error: (err: unknown) => {
        this.loadError.set(errorMessage(err));
        this.overview.set({ streams: [], moments: [], clips: [] });
      },
    });
  }

  protected analyze(): void {
    const url = this.url().trim();
    if (!url) {
      return;
    }
    this.submitting.set(true);
    this.formError.set(null);
    this.streamsApi.createFromUrl(url).subscribe({
      next: (stream) => {
        this.toast.success(`${stream.title ?? stream.externalId} added. Click “Watch the chat” to start.`);
        this.router.navigate(['/streams', stream.id]);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.formError.set(
          err instanceof HttpErrorResponse && err.status === 409
            ? 'This stream is already in your list.'
            : errorMessage(err),
        );
      },
    });
  }

  /** "x3.2": how many times more messages than usual. */
  protected ratio(messages: number, avg: number): number {
    return messages / Math.max(avg, 1);
  }
}
