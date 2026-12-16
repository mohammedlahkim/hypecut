import { Injectable, signal } from '@angular/core';

export type ToastTone = 'success' | 'info' | 'danger';

export interface Toast {
  id: number;
  tone: ToastTone;
  message: string;
}

/** Small notifications shown at the bottom right after an action ("Clip deleted"…). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<Toast[]>([]);
  private nextId = 1;

  success(message: string): void {
    this.show('success', message);
  }

  info(message: string): void {
    this.show('info', message);
  }

  error(message: string): void {
    this.show('danger', message, 6000);
  }

  dismiss(id: number): void {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  private show(tone: ToastTone, message: string, durationMs = 3500): void {
    const id = this.nextId++;
    this.toasts.update((list) => [...list, { id, tone, message }].slice(-4)); // at most 4 on screen
    setTimeout(() => this.dismiss(id), durationMs);
  }
}
