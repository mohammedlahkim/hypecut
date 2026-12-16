import { Injectable, signal } from '@angular/core';

export interface ConfirmOptions {
  title: string;
  message: string;
  /** Text of the confirm button, e.g. "Delete". */
  confirmLabel: string;
  /** Red button for destructive actions. */
  danger?: boolean;
}

interface PendingConfirm extends ConfirmOptions {
  resolve: (ok: boolean) => void;
}

/**
 * In-app replacement for window.confirm(): `if (await confirm.ask({...})) { ... }`.
 * The ConfirmDialog component in the app shell shows the request.
 */
@Injectable({ providedIn: 'root' })
export class ConfirmService {
  readonly pending = signal<PendingConfirm | null>(null);

  ask(options: ConfirmOptions): Promise<boolean> {
    this.pending()?.resolve(false); // a new question cancels an unanswered one
    return new Promise((resolve) => this.pending.set({ ...options, resolve }));
  }

  answer(ok: boolean): void {
    const pending = this.pending();
    this.pending.set(null);
    pending?.resolve(ok);
  }
}
