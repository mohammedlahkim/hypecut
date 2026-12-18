import { Component, input } from '@angular/core';
import { LucideAngularModule, LucideIconData } from 'lucide-angular';

import { CountUp } from './count-up';

export type StatTone = 'purple' | 'cyan' | 'pink' | 'neutral';

/** A KPI tile: icon, label, big animated number, optional hint. value = null shows a loading skeleton. */
@Component({
  selector: 'hc-stat-card',
  imports: [LucideAngularModule, CountUp],
  template: `
    <div class="top">
      <span class="label">{{ label() }}</span>
      <span class="icon"><lucide-icon [img]="icon()" [size]="16" /></span>
    </div>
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
      padding: 1rem 1.1rem;
      border-radius: var(--hc-radius-lg);
      background: var(--hc-card);
      border: 1px solid var(--hc-border);
      box-shadow: var(--hc-shadow);
      transition: border-color var(--hc-base) var(--hc-ease), transform var(--hc-base) var(--hc-ease);
      --tone: var(--hc-text-2);
      --tone-bg: var(--hc-elevated);
    }
    :host([data-tone='purple']) { --tone: var(--hc-purple-bright); --tone-bg: rgba(255, 210, 63, 0.12); }
    :host([data-tone='cyan']) { --tone: var(--hc-cyan); --tone-bg: rgba(111, 125, 255, 0.1); }
    :host([data-tone='pink']) { --tone: #ff6fa8; --tone-bg: rgba(255, 61, 139, 0.12); }
    :host(:hover) { border-color: var(--hc-border-strong); }
    .top { display: flex; align-items: center; justify-content: space-between; }
    .label { font-size: 0.8125rem; color: var(--hc-text-2); }
    .icon {
      display: grid; place-items: center; width: 30px; height: 30px;
      border-radius: var(--hc-radius-sm); color: var(--tone); background: var(--tone-bg);
    }
    .value { font-family: var(--hc-font-display); font-size: 2.25rem; font-weight: 700; font-stretch: 92%; letter-spacing: -0.03em; line-height: 1; }
    .suffix { margin-left: 0.2rem; font-size: 0.9rem; font-weight: 500; color: var(--hc-text-3); }
    .value-skeleton { height: 1.9rem; width: 60%; }
    .hint { font-size: 0.75rem; color: var(--hc-text-3); }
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
