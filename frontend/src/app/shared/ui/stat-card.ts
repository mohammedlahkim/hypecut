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
      <!-- re-created when the value changes, so a scanline sweeps over the new number -->
      @for (v of [value()]; track v) {
        <div class="value">
          <hc-count-up [value]="value()!" [format]="format()" />@if (suffix()) {<span class="suffix">{{ suffix() }}</span>}
        </div>
      }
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
    .value {
      position: relative;
      overflow: hidden;
      font-family: var(--hc-font-display);
      font-size: 2.25rem; font-weight: 600; line-height: 1.05; letter-spacing: -0.02em;
      font-variant-numeric: tabular-nums;
    }
    /* the scanline: a thin lime band that sweeps down once over a new value */
    .value::after {
      content: '';
      position: absolute;
      inset: 0;
      background: linear-gradient(180deg, transparent 40%, rgba(198, 255, 61, 0.55) 50%, transparent 60%);
      background-size: 100% 220%;
      mix-blend-mode: screen;
      pointer-events: none;
      animation: hc-scan 900ms var(--hc-ease) both;
    }
    @keyframes hc-scan {
      from { background-position: 0 100%; opacity: 1; }
      to { background-position: 0 -20%; opacity: 0; }
    }
    @media (prefers-reduced-motion: reduce) {
      .value::after { animation: none; opacity: 0; }
    }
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
