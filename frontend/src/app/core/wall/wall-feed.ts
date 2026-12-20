import { DestroyRef, Injectable, inject, signal } from '@angular/core';

import { HypeLive } from '../api/hype-live';
import { HypeResult } from '../api/models';
import { StreamsApi } from '../api/streams-api';
import { OverviewDataService } from '../overview/overview-data';
import { WallTile, applyResult, emptyTile } from './wall-tile';

/**
 * The live score of every watched stream, on ONE connection. Shared by the wall and the Hype Zone.
 * Provided by each page (`providers: [WallFeed]`): the connection closes when the page is left.
 */
@Injectable()
export class WallFeed {
  private readonly live = inject(HypeLive);
  private readonly streamsApi = inject(StreamsApi);

  readonly loading = signal(true);
  readonly tiles = signal<WallTile[]>([]);
  readonly connected = signal(false);
  /** Read out by screen readers: only highlights, never every score. */
  readonly announcement = signal('');
  /** Browser time, ticking every second: drives the flash and the "quiet" state. */
  readonly now = signal(Date.now());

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

  /** A score from a stream that started being watched after the page opened: fetch its name, then add a tile. */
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
}
