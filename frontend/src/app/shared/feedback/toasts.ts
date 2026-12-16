import { Component, inject } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../ui/icons';
import { ToastService } from './toast.service';

/** Renders the toasts of ToastService. Placed once, in the app shell. */
@Component({
  selector: 'hc-toasts',
  imports: [LucideAngularModule],
  template: `
    @for (t of toasts.toasts(); track t.id) {
      <div class="toast" [attr.data-tone]="t.tone" [attr.role]="t.tone === 'danger' ? 'alert' : 'status'">
        <lucide-icon [img]="t.tone === 'success' ? icons.CircleCheck : t.tone === 'danger' ? icons.CircleAlert : icons.Sparkles" [size]="17" />
        <span>{{ t.message }}</span>
        <button class="btn-ghost btn-sm btn-icon" (click)="toasts.dismiss(t.id)" aria-label="Dismiss">
          <lucide-icon [img]="icons.X" [size]="14" />
        </button>
      </div>
    }
  `,
  styles: `
    :host {
      position: fixed; right: 1.25rem; bottom: 1.25rem; z-index: 1000;
      display: flex; flex-direction: column; gap: 0.5rem; align-items: flex-end;
      pointer-events: none;
    }
    .toast {
      --tone: var(--hc-purple-bright);
      pointer-events: auto;
      display: flex; align-items: center; gap: 0.6rem;
      width: min(360px, calc(100vw - 2.5rem));
      padding: 0.6rem 0.5rem 0.6rem 0.9rem;
      border-radius: var(--hc-radius);
      background: color-mix(in srgb, var(--hc-elevated) 92%, transparent);
      backdrop-filter: blur(10px);
      border: 1px solid var(--hc-border-strong);
      border-left: 3px solid var(--tone);
      box-shadow: var(--hc-shadow-lift);
      font-size: 0.875rem;
      animation: hc-fade-up var(--hc-base) var(--hc-ease);
    }
    .toast[data-tone='success'] { --tone: var(--hc-success); }
    .toast[data-tone='danger'] { --tone: var(--hc-danger); }
    .toast > lucide-icon { color: var(--tone); flex-shrink: 0; }
    span { flex: 1; }
    @media (max-width: 600px) {
      :host { left: 0.75rem; right: 0.75rem; bottom: 0.75rem; align-items: stretch; }
      .toast { max-width: none; }
    }
  `,
})
export class Toasts {
  protected readonly toasts = inject(ToastService);
  protected readonly icons = Icons;
}
