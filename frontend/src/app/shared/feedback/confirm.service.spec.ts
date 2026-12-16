import { TestBed } from '@angular/core/testing';

import { ConfirmService } from './confirm.service';

describe('ConfirmService', () => {
  it('resolves with the answer and clears the request', async () => {
    const confirm = TestBed.inject(ConfirmService);
    const answer = confirm.ask({ title: 'Delete?', message: 'Sure?', confirmLabel: 'Delete' });
    expect(confirm.pending()?.title).toBe('Delete?');
    confirm.answer(true);
    expect(await answer).toBe(true);
    expect(confirm.pending()).toBeNull();
  });

  it('cancels an unanswered question when a new one comes', async () => {
    const confirm = TestBed.inject(ConfirmService);
    const first = confirm.ask({ title: 'A', message: '', confirmLabel: 'OK' });
    confirm.ask({ title: 'B', message: '', confirmLabel: 'OK' });
    expect(await first).toBe(false);
    expect(confirm.pending()?.title).toBe('B');
  });
});
