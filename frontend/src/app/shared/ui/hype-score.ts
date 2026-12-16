import { Component, computed, input } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { HYPE_LEVEL_LABEL, hypeLevel } from '../../core/hype/hype-level';
import { Icons } from './icons';

/** Hype score pill, colored by level (purple → cyan → pink → red-pink). Viral scores glow softly. */
@Component({
  selector: 'hc-hype-score',
  imports: [LucideAngularModule],
  template: `
    <lucide-icon [img]="icons.Flame" [size]="13" [strokeWidth]="2.25" />
    <span class="num">{{ score() }}</span>
    @if (showLabel()) {
      <span class="label">{{ label() }}</span>
    }
  `,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 0.3rem;
      height: 22px;
      padding: 0 0.5rem;
      border-radius: 999px;
      font-size: 0.75rem;
      font-weight: 700;
      color: var(--level-color);
      background: var(--level-bg);
      border: 1px solid color-mix(in srgb, var(--level-color) 35%, transparent);
      white-space: nowrap;
    }
    :host([data-level='viral']) { box-shadow: 0 0 14px -2px rgba(244, 63, 94, 0.55); }
    .label { font-weight: 500; opacity: 0.85; }
  `,
  host: { '[attr.data-level]': 'level()' },
})
export class HypeScore {
  readonly score = input.required<number>();
  readonly showLabel = input(false);

  protected readonly icons = Icons;
  protected readonly level = computed(() => hypeLevel(this.score()));
  protected readonly label = computed(() => HYPE_LEVEL_LABEL[this.level()]);
}
