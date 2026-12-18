import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { HypeLive } from '../../core/api/hype-live';
import { HypeResult } from '../../core/api/models';
import { StreamsApi } from '../../core/api/streams-api';
import { HYPE_LEVEL_COLOR, HYPE_LEVEL_LABEL, hypeLevel } from '../../core/hype/hype-level';
import { OverviewDataService } from '../../core/overview/overview-data';
import { timeAgo } from '../../core/time/time';
import { HISTORY_POINTS, WallTile, applyResult, emptyTile, isFlashing, isStale } from '../../core/wall/wall-tile';
import { EmptyState } from '../../shared/ui/empty-state';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';

/**
 * The multi-stream wall: one tile per watched stream, live. All tiles share ONE connection to the backend.
 * A tile flashes when its stream hits a highlight; a stream that starts being watched later gets a tile by itself.
 */
@Component({
  selector: 'hc-wall',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, LucideAngularModule, PlatformBadge, EmptyState],
  templateUrl: './wall.html',
  styleUrl: './wall.scss',
})
export class Wall {
  private readonly live = inject(HypeLive);
  private readonly streamsApi = inject(StreamsApi);

  protected readonly icons = Icons;
  protected readonly loading = signal(true);
  protected readonly tiles = signal<WallTile[]>([]);
  protected readonly connected = signal(false);
  /** Read out by screen readers: only highlights, never every score. */
  protected readonly announcement = signal('');
  /** Browser time, ticking every second: drives the flash and the "quiet" state. */
  protected readonly now = signal(Date.now());

  protected readonly hottest = computed(() => {
    let best: WallTile | null = null;
    for (const t of this.tiles()) {
      if (t.score !== null && !isStale(t, this.now()) && (best === null || t.score > (best.score ?? 0))) best = t;
    }
    return best;
  });

  /** Ids asked to the backend once, so an unknown stream is fetched only one time. */
  private readonly fetching = new Set<string>();

  constructor() {
    const destroyRef = inject(DestroyRef);

    inject(OverviewDataService)
      .load()
      .subscribe({
        next: (data) => {
          const known = new Map(this.tiles().map((t) => [t.streamId, t])); // scores that arrived during loading
          const tiles = data.streams
            .filter((s) => s.watching)
            .map((s) => {
              const last = s.highlights.at(-1)?.detectedAt ?? null;
              return known.get(s.stream.id) ?? emptyTile(s.stream.id, s.stream.externalId, s.stream.platform, s.highlights.length, last);
            });
          this.tiles.set(tiles);
          this.loading.set(false);
        },
        error: () => this.loading.set(false),
      });

    const sub = this.live.connectAll().subscribe((event) => {
      if (event.type === 'connected') this.connected.set(true);
      else if (event.type === 'reconnecting') this.connected.set(false);
      else this.receive(event.result);
    });

    const timer = setInterval(() => this.now.set(Date.now()), 1000);
    destroyRef.onDestroy(() => {
      sub.unsubscribe();
      clearInterval(timer);
    });
  }

  private receive(result: HypeResult): void {
    const now = Date.now();
    this.now.set(now);
    this.connected.set(true);
    const index = this.tiles().findIndex((t) => t.streamId === result.streamId);
    if (index === -1) {
      this.addLater(result, now);
      return;
    }
    const tile = applyResult(this.tiles()[index], result, now);
    this.tiles.update((all) => all.map((t, i) => (i === index ? tile : t)));
    if (result.highlight) this.announcement.set(`Highlight on ${tile.channel}: hype ${result.score}`);
  }

  /** A score from a stream that started being watched after the wall opened: fetch its name, then add a tile. */
  private addLater(result: HypeResult, now: number): void {
    if (this.fetching.has(result.streamId)) return;
    this.fetching.add(result.streamId);
    this.streamsApi.get(result.streamId).subscribe({
      next: (stream) => {
        if (this.tiles().some((t) => t.streamId === stream.id)) return;
        const tile = applyResult(emptyTile(stream.id, stream.externalId, stream.platform), result, now);
        this.tiles.update((all) => [...all, tile]);
      },
      error: () => this.fetching.delete(result.streamId),
    });
  }

  protected flashing(tile: WallTile): boolean {
    return isFlashing(tile, this.now());
  }

  protected quiet(tile: WallTile): boolean {
    return isStale(tile, this.now());
  }

  protected color(tile: WallTile): string {
    return tile.score === null ? 'var(--hc-text-3)' : HYPE_LEVEL_COLOR[hypeLevel(tile.score)];
  }

  protected label(tile: WallTile): string {
    if (tile.score === null) return 'Waiting';
    return HYPE_LEVEL_LABEL[hypeLevel(tile.score)];
  }

  /** The last 3 minutes as SVG points: x across the tile, score 0 at the bottom and 100 at the top. */
  protected points(tile: WallTile): string {
    const step = 100 / (HISTORY_POINTS - 1);
    const offset = HISTORY_POINTS - tile.history.length; // newest point always on the right edge
    return tile.history.map((s, i) => `${((offset + i) * step).toFixed(2)},${(40 - s * 0.4).toFixed(2)}`).join(' ');
  }

  protected ago(iso: string | null): string {
    return iso ? timeAgo(iso, new Date(this.now())) : '';
  }
}
