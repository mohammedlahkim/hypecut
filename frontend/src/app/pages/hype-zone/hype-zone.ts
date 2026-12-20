import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { HYPE_LEVEL_COLOR, hypeLevel } from '../../core/hype/hype-level';
import { playerUrl } from '../../core/player-url';
import { WallFeed } from '../../core/wall/wall-feed';
import { WallTile } from '../../core/wall/wall-tile';
import { Zone, nextZone } from '../../core/wall/zone';
import { EmptyState } from '../../shared/ui/empty-state';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';

/** One player that goes by itself to the watched stream whose chat is the hottest. */
@Component({
  selector: 'hc-hype-zone',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, LucideAngularModule, EmptyState, PlatformBadge],
  providers: [WallFeed],
  templateUrl: './hype-zone.html',
  styleUrl: './hype-zone.scss',
})
export class HypeZone {
  private readonly sanitizer = inject(DomSanitizer);
  protected readonly feed = inject(WallFeed);
  protected readonly icons = Icons;

  protected readonly zone = signal<Zone>({ id: null, since: 0 });
  /** True = stay on this stream, whatever happens elsewhere. */
  protected readonly locked = signal(false);
  protected readonly sound = signal(false);

  protected readonly current = computed(() => this.feed.tiles().find((t) => t.streamId === this.zone().id) ?? null);
  /** The others, hottest first. */
  protected readonly ranking = computed(() => [...this.feed.tiles()].sort((a, b) => (b.score ?? -1) - (a.score ?? -1)));

  /** Changes only with the stream or the sound: a new score must not reload the player. */
  private readonly address = computed(() => {
    const tile = this.current();
    return tile
      ? playerUrl({ platform: tile.platform, sourceType: 'LIVE', externalId: tile.channel }, location.hostname, {
          autoplay: true,
          muted: !this.sound(),
        })
      : null;
  });
  protected readonly player = computed(() => {
    const url = this.address();
    return url ? this.sanitizer.bypassSecurityTrustResourceUrl(url) : null; // built from our own templates only
  });

  constructor() {
    effect(() => {
      const tiles = this.feed.tiles();
      const now = this.feed.now();
      if (this.feed.loading()) return;
      const zone = untracked(this.zone);
      const gone = !tiles.some((t) => t.streamId === zone.id);
      if (this.locked() && !gone) return;
      this.zone.set(nextZone(zone, tiles, now));
    });
  }

  /** The user knows better: go there and stay there. */
  protected show(tile: WallTile): void {
    this.zone.set({ id: tile.streamId, since: Date.now() });
    this.locked.set(true);
  }

  protected color(tile: WallTile): string {
    return tile.score === null ? 'var(--hc-text-3)' : HYPE_LEVEL_COLOR[hypeLevel(tile.score)];
  }
}
