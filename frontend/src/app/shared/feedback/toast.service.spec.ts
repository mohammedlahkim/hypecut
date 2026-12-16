import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { ToastService } from './toast.service';

describe('ToastService', () => {
  afterEach(() => vi.useRealTimers());

  it('shows a toast and removes it after a while', () => {
    vi.useFakeTimers();
    const toasts = TestBed.inject(ToastService);
    toasts.success('Clip deleted');
    expect(toasts.toasts()).toEqual([{ id: 1, tone: 'success', message: 'Clip deleted' }]);
    vi.advanceTimersByTime(4000);
    expect(toasts.toasts()).toEqual([]);
  });

  it('keeps at most 4 toasts', () => {
    const toasts = TestBed.inject(ToastService);
    for (let i = 0; i < 6; i++) toasts.info(`n${i}`);
    expect(toasts.toasts().map((t) => t.message)).toEqual(['n2', 'n3', 'n4', 'n5']);
  });
});
