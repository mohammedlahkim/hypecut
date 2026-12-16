import { Component, input } from '@angular/core';
import { LucideAngularModule, LucideIconData } from 'lucide-angular';

/** Friendly "nothing here yet" block. Put an optional action (button/link) inside the tag. */
@Component({
  selector: 'hc-empty-state',
  imports: [LucideAngularModule],
  template: `
    <span class="icon"><lucide-icon [img]="icon()" [size]="20" /></span>
    <strong>{{ title() }}</strong>
    @if (text()) {
      <p>{{ text() }}</p>
    }
    <ng-content />
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 0.5rem;
      padding: 2rem 1.25rem;
      text-align: center;
      border-radius: var(--hc-radius-lg);
      border: 1px dashed var(--hc-border-strong);
      background: radial-gradient(ellipse at top, rgba(139, 92, 246, 0.06), transparent 70%);
    }
    :host([compact]) { padding: 1.25rem 1rem; }
    .icon {
      display: grid; place-items: center; width: 42px; height: 42px; margin-bottom: 0.25rem;
      border-radius: 12px; color: var(--hc-purple-bright);
      background: rgba(139, 92, 246, 0.1); border: 1px solid rgba(139, 92, 246, 0.25);
    }
    strong { font-size: 0.9375rem; font-weight: 600; }
    p { max-width: 42ch; font-size: 0.8125rem; color: var(--hc-text-2); }
    ::ng-deep > button, ::ng-deep > a { margin-top: 0.5rem; }
  `,
})
export class EmptyState {
  readonly icon = input.required<LucideIconData>();
  readonly title = input.required<string>();
  readonly text = input<string>();
}
