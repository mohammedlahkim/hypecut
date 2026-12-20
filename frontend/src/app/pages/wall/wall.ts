import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { HYPE_LEVEL_COLOR, HYPE_LEVEL_LABEL, hypeLevel } from '../../core/hype/hype-level';
import { timeAgo } from '../../core/time/time';
import { WallFeed } from '../../core/wall/wall-feed';
import { HISTORY_POINTS, WallTile, isFlashing, isStale } from '../../core/wall/wall-tile';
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
  providers: [WallFeed],
  templateUrl: './wall.html',
  styleUrl: './wall.scss',
})
export class Wall {
  private readonly feed = inject(WallFeed);
  protected readonly icons = Icons;
  protected readonly loading = this.feed.loading;
  protected readonly tiles = this.feed.tiles;
  protected readonly connected = this.feed.connected;
  protected readonly announcement = this.feed.announcement;
  protected readonly now = this.feed.now;

  protected readonly hottest = computed(() => {
    let best: WallTile | null = null;
    for (const t of this.tiles()) {
      if (t.score !== null && !isStale(t, this.now()) && (best === null || t.score > (best.score ?? 0))) best = t;
    }
    return best;
  });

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
