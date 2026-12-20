import { signal } from '@angular/core';
import { ServerFeatures } from '../../core/server-features';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { expect, it } from 'vitest';

import { ClipsApi } from '../../core/api/clips-api';
import { Clips } from './clips';

const clip = (id: string, status = 'READY') => ({
  id, status, highlightId: 'h', sourceVideo: id + '.webm', startSeconds: 0, durationSeconds: 30,
  createdAt: '2026-12-20T10:00:00Z', fileUrl: status === 'READY' ? `/api/clips/${id}/file` : null, error: null,
});

it('"To pick" shows the ready clips without a vertical version', async () => {
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: ServerFeatures, useValue: { localVideos: signal(true), keepClipsDays: signal(0) } },
      {
        provide: ClipsApi,
        useValue: {
          videos: () => of([]),
          list: () => of([clip('picked'), clip('waiting'), clip('broken', 'FAILED')]),
          verticals: () => of(['picked']),
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(Clips);
  fixture.detectChanges();
  await fixture.whenStable();
  const el = fixture.nativeElement as HTMLElement;
  [...el.querySelectorAll<HTMLButtonElement>('.seg')].find((b) => b.textContent?.includes('To pick'))!.click();
  fixture.detectChanges();
  const links = [...el.querySelectorAll('a[href$="/vertical"]')];
  expect(links.map((a) => a.getAttribute('href'))).toEqual(['/app/clips/waiting/vertical']);
  expect(links[0].textContent).toContain('Make vertical');
});
