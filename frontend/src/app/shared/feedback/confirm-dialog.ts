import { Component, ElementRef, effect, inject, viewChild } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../ui/icons';
import { ConfirmService } from './confirm.service';

/** Native <dialog> that shows ConfirmService questions. Placed once, in the app shell. */
@Component({
  selector: 'hc-confirm-dialog',
  imports: [LucideAngularModule],
  template: `
    <dialog #dialog (close)="confirm.answer(false)" (click)="onBackdrop($event)" aria-labelledby="confirm-title">
      @if (confirm.pending(); as q) {
        <div class="box">
          <span class="icon" [class.danger]="q.danger">
            <lucide-icon [img]="q.danger ? icons.Trash2 : icons.CircleAlert" [size]="20" />
          </span>
          <h3 id="confirm-title">{{ q.title }}</h3>
          <p class="muted">{{ q.message }}</p>
          <div class="actions">
            <button class="btn-ghost cancel" (click)="dialog.close()">Cancel</button>
            <button [class.btn-danger]="q.danger" (click)="accept()">{{ q.confirmLabel }}</button>
          </div>
        </div>
      }
    </dialog>
  `,
  styles: `
    dialog {
      width: min(420px, calc(100vw - 2rem));
      padding: 0;
      border: 1px solid var(--hc-border-strong);
      border-radius: 16px;
      background: var(--hc-card);
      color: var(--hc-text);
      box-shadow: var(--hc-shadow-lift);
    }
    dialog:focus { outline: none; }
    dialog::backdrop { background: rgba(5, 5, 10, 0.7); backdrop-filter: blur(4px); }
    dialog[open] { animation: hc-pop var(--hc-base) var(--hc-ease); }
    .box { display: flex; flex-direction: column; gap: 0.5rem; padding: 1.4rem; }
    .icon {
      display: grid; place-items: center; width: 42px; height: 42px; margin-bottom: 0.35rem;
      border-radius: var(--hc-radius-sm); color: var(--hc-text-2); background: var(--hc-elevated);
    }
    .icon.danger { color: var(--hc-danger); background: rgba(255, 92, 122, 0.12); }
    h3 { font-size: 1.05rem; }
    p { margin: 0; font-size: 0.9rem; }
    .actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
  `,
})
export class ConfirmDialog {
  protected readonly confirm = inject(ConfirmService);
  protected readonly icons = Icons;
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const el = this.dialog().nativeElement;
      if (this.confirm.pending() && !el.open) {
        el.showModal();
        // safest default for a destructive question: focus "Cancel" (once the content is rendered)
        setTimeout(() => el.querySelector<HTMLButtonElement>('.cancel')?.focus());
      }
    });
  }

  protected accept(): void {
    this.confirm.answer(true); // answer first, so the (close) event's "false" is ignored
    this.dialog().nativeElement.close();
  }

  protected onBackdrop(event: MouseEvent): void {
    if (event.target === event.currentTarget) {
      this.dialog().nativeElement.close();
    }
  }
}
