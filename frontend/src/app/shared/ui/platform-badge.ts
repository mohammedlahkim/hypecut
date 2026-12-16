import { Component, computed, input } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Platform } from '../../core/api/models';
import { Icons } from './icons';

/** Twitch / Kick / YouTube badge in the platform's color. */
@Component({
  selector: 'hc-platform-badge',
  imports: [LucideAngularModule],
  template: `
    <span class="badge" [attr.data-platform]="platform()">
      @if (icon(); as img) {
        <lucide-icon [img]="img" [size]="11" [strokeWidth]="2.5" />
      } @else {
        <span class="k">K</span>
      }
      {{ platform() }}
    </span>
  `,
  styles: `
    :host { display: inline-flex; }
    .k { font-weight: 900; font-size: 0.7rem; }
  `,
})
export class PlatformBadge {
  readonly platform = input.required<Platform>();

  /** Lucide has Twitch and YouTube logos; Kick gets a "K" mark. */
  protected readonly icon = computed(() => {
    switch (this.platform()) {
      case 'TWITCH':
        return Icons.Twitch;
      case 'YOUTUBE':
        return Icons.Youtube;
      default:
        return null;
    }
  });
}
