import { Component, computed, input, signal } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Stream } from '../../core/api/models';
import { thumbnailUrl } from '../../core/player-url';
import { Icons } from './icons';

/**
 * 16:9 stream preview: the platform's public image when there is one, otherwise a designed placeholder
 * in the platform's color. Content projected inside (badges, LIVE pill...) is laid over the image.
 */
@Component({
  selector: 'hc-stream-thumb',
  imports: [LucideAngularModule],
  template: `
    @if (src() && !failed()) {
      <img [src]="src()" alt="" loading="lazy" (error)="failed.set(true)" />
    } @else {
      <div class="placeholder">
        @switch (stream().platform) {
          @case ('TWITCH') { <lucide-icon [img]="icons.Twitch" [size]="28" /> }
          @case ('YOUTUBE') { <lucide-icon [img]="icons.Youtube" [size]="28" /> }
          @default { <span class="k">K</span> }
        }
      </div>
    }
    <div class="overlay"><ng-content /></div>
  `,
  styles: `
    :host {
      position: relative;
      display: block;
      aspect-ratio: 16 / 9;
      overflow: hidden;
      border-radius: var(--hc-radius);
      background: var(--hc-bg-2);
      --p: 139, 92, 246;
    }
    :host([data-platform='TWITCH']) { --p: 145, 70, 255; }
    :host([data-platform='KICK']) { --p: 83, 252, 24; }
    :host([data-platform='YOUTUBE']) { --p: 255, 0, 51; }
    img {
      width: 100%; height: 100%; object-fit: cover; display: block;
      transition: transform var(--hc-slow) var(--hc-ease);
    }
    .placeholder {
      display: grid; place-items: center; width: 100%; height: 100%;
      color: rgba(var(--p), 0.85);
      background:
        radial-gradient(circle at 30% 20%, rgba(var(--p), 0.22), transparent 60%),
        radial-gradient(circle at 80% 90%, rgba(139, 92, 246, 0.18), transparent 55%),
        linear-gradient(rgba(255, 255, 255, 0.025) 1px, transparent 1px) 0 0 / 100% 14px,
        var(--hc-bg-2);
    }
    .k { font-size: 2rem; font-weight: 900; letter-spacing: -0.04em; }
    .overlay {
      position: absolute; inset: 0; padding: 0.5rem;
      display: flex; align-items: flex-start; justify-content: space-between; gap: 0.4rem;
      background: linear-gradient(180deg, rgba(0, 0, 0, 0.45), transparent 45%, transparent 70%, rgba(0, 0, 0, 0.35));
      pointer-events: none;
    }
  `,
  host: { '[attr.data-platform]': 'stream().platform' },
})
export class StreamThumb {
  readonly stream = input.required<Stream>();
  /**
   * Twitch only has a preview while the channel is live (otherwise a grey "offline" image):
   * use it only when we know the chat is being watched live.
   */
  readonly live = input(false);

  protected readonly icons = Icons;
  protected readonly src = computed(() =>
    this.stream().platform === 'TWITCH' && !this.live() ? null : thumbnailUrl(this.stream()),
  );
  protected readonly failed = signal(false);
}
