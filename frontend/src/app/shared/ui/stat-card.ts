import { Component, input } from '@angular/core';
import { LucideAngularModule, LucideIconData } from 'lucide-angular';

import { CountUp } from './count-up';

export type StatTone = 'purple' | 'cyan' | 'pink' | 'neutral';

/** A figure: label, big animated number, optional hint. Sits in a .stats strip. value = null shows a loading skeleton.
 *  tone is kept for old markup and no longer changes the colour. */
@Component({
  selector: 'hc-stat-card',
  imports: [LucideAngularModule, CountUp],
  template: `
    <span class="label"><lucide-icon [img]="icon()" [size]="14" />{{ label() }}</span>
    @if (value() === null) {
      <div class="skeleton value-skeleton"></div>
    } @else {
      <div class="value">
        <hc-count-up [value]="value()!" [format]="format()" />@if (suffix()) {<span class="suffix">{{ suffix() }}</span>}
      </div>
    }
    @if (hint()) {
      <span class="hint">{{ hint() }}</span>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      padding: 1.1rem 1.25rem;
      min-width: 0;
    }
    .label {
      display: flex; align-items: center; gap: 0.45rem;
      font-size: 0.8125rem; color: var(--hc-text-2);
      lucide-icon { color: var(--hc-text-3); }
    }
    .value { font-size: 2.25rem; font-weight: 600; line-height: 1; font-variant-numeric: tabular-nums; }
    .suffix { margin-left: 0.2rem; font-size: 0.9rem; font-weight: 500; color: var(--hc-text-3); }
    .value-skeleton { height: 1.9rem; width: 60%; }
    .hint { font-size: 0.8125rem; color: var(--hc-text-3); }
  `,
  host: { '[attr.data-tone]': 'tone()' },
})
export class StatCard {
  readonly label = input.required<string>();
  readonly icon = input.required<LucideIconData>();
  readonly value = input.required<number | null>();
  readonly tone = input<StatTone>('neutral');
  readonly suffix = input<string>();
  readonly hint = input<string>();
  readonly format = input('1.0-0');
}
