import { Component, DestroyRef, effect, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';

/**
 * A number that counts up (or down) to its new value, ~600 ms, eased.
 * Shows the final value at once for users who prefer reduced motion.
 */
@Component({
  selector: 'hc-count-up',
  imports: [DecimalPipe],
  template: `{{ shown() | number: format() }}`,
  host: { class: 'num' },
})
export class CountUp {
  readonly value = input.required<number>();
  /** DecimalPipe format, e.g. '1.0-0' or '1.1-1'. */
  readonly format = input('1.0-0');

  protected readonly shown = signal(0);
  private frame = 0;

  constructor() {
    inject(DestroyRef).onDestroy(() => cancelAnimationFrame(this.frame));
    effect(() => this.animateTo(this.value()));
  }

  private animateTo(target: number): void {
    cancelAnimationFrame(this.frame);
    const reduced = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
    const from = this.shown();
    if (reduced || from === target || typeof requestAnimationFrame !== 'function') {
      this.shown.set(target);
      return;
    }
    const start = performance.now();
    const duration = 600;
    const step = (now: number) => {
      const t = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - t, 3); // ease-out cubic
      this.shown.set(from + (target - from) * eased);
      if (t < 1) {
        this.frame = requestAnimationFrame(step);
      }
    };
    this.frame = requestAnimationFrame(step);
  }
}
