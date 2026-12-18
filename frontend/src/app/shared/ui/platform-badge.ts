import { Component, computed, input } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Platform } from '../../core/api/models';
import { Icons } from './icons';

const PLATFORM_LABEL: Record<string, string> = { TWITCH: 'Twitch', KICK: 'Kick', YOUTUBE: 'YouTube' };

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
      {{ label() }}
    </span>
  `,
  styles: `
    :host { display: inline-flex; }
    .k { font-weight: 700; font-size: 0.75rem; }
  `,
})
export class PlatformBadge {
  readonly platform = input.required<Platform>();

  /** Sentence case, never tracked capitals: "Twitch", "Kick", "YouTube". */
  protected readonly label = computed(() => PLATFORM_LABEL[this.platform()] ?? this.platform());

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
