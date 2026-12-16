import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LucideAngularModule } from 'lucide-angular';

import { Platform } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { OverviewDataService, StreamSummary } from '../../core/overview/overview-data';
import { AnalyzeLauncher } from '../../layout/analyze-launcher';
import { EmptyState } from '../../shared/ui/empty-state';
import { Icons } from '../../shared/ui/icons';
import { StreamCard } from '../../shared/ui/stream-card';

type PlatformFilter = 'ALL' | Platform;

/** Every tracked stream, searchable and filterable by platform / live state. */
@Component({
  selector: 'app-streams',
  imports: [FormsModule, LucideAngularModule, StreamCard, EmptyState],
  templateUrl: './streams.html',
  styleUrl: './streams.scss',
})
export class Streams {
  private readonly data = inject(OverviewDataService);
  protected readonly launcher = inject(AnalyzeLauncher);
  protected readonly icons = Icons;

  protected readonly summaries = signal<StreamSummary[] | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly query = signal('');
  protected readonly platform = signal<PlatformFilter>('ALL');
  protected readonly watchingOnly = signal(false);

  protected readonly platforms: { value: PlatformFilter; label: string }[] = [
    { value: 'ALL', label: 'All' },
    { value: 'TWITCH', label: 'Twitch' },
    { value: 'KICK', label: 'Kick' },
    { value: 'YOUTUBE', label: 'YouTube' },
  ];

  protected readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    return (this.summaries() ?? [])
      .filter((s) => this.platform() === 'ALL' || s.stream.platform === this.platform())
      .filter((s) => !this.watchingOnly() || s.watching)
      .filter((s) => !q || (s.stream.title ?? s.stream.externalId).toLowerCase().includes(q))
      .sort((a, b) => Number(b.watching) - Number(a.watching) || b.stream.createdAt.localeCompare(a.stream.createdAt));
  });

  protected readonly count = (p: PlatformFilter) =>
    (this.summaries() ?? []).filter((s) => p === 'ALL' || s.stream.platform === p).length;
  protected readonly watchingCount = computed(() => (this.summaries() ?? []).filter((s) => s.watching).length);

  constructor() {
    this.data.load().subscribe({
      next: (data) => this.summaries.set(data.streams),
      error: (err: unknown) => {
        this.summaries.set([]);
        this.error.set(errorMessage(err));
      },
    });
  }

  protected reset(): void {
    this.query.set('');
    this.platform.set('ALL');
    this.watchingOnly.set(false);
  }
}
