import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Subject, of } from 'rxjs';
import { expect, it } from 'vitest';

import { HypeLive, LiveEvent } from '../../core/api/hype-live';
import { HypeResult } from '../../core/api/models';
import { StreamsApi } from '../../core/api/streams-api';
import { OverviewDataService } from '../../core/overview/overview-data';
import { HypeZone } from './hype-zone';

const summary = (id: string) => ({ stream: { id, externalId: id, platform: 'TWITCH' }, highlights: [], bestScore: null, watching: true });

async function setup(ids: string[]) {
  const live = new Subject<LiveEvent>();
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: OverviewDataService, useValue: { load: () => of({ streams: ids.map(summary), moments: [], clips: [] }) } },
      { provide: HypeLive, useValue: { connectAll: () => live } },
      { provide: StreamsApi, useValue: {} },
    ],
  });
  const fixture = TestBed.createComponent(HypeZone);
  const settle = async () => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };
  await settle();
  const el = fixture.nativeElement as HTMLElement;
  const score = async (streamId: string, value: number) => {
    live.next({ type: 'hype', result: { streamId, score: value, highlight: false } as HypeResult });
    await settle();
  };
  return { el, settle, score, frame: () => el.querySelector('iframe')! };
}

it('does not reload the player for a new score, and follows a click until it is released', async () => {
  const t = await setup(['calm', 'wild']);
  expect(t.frame().src).toContain('channel=calm');
  expect(t.frame().src).toContain('muted=true');
  const before = t.frame();
  await t.score('calm', 12);
  expect(t.frame()).toBe(before);

  [...t.el.querySelectorAll<HTMLButtonElement>('.other')].find((b) => b.textContent?.includes('wild'))!.click();
  await t.settle();
  expect(t.frame().src).toContain('channel=wild');
  expect(t.el.querySelector('[data-action="lock"]')?.getAttribute('aria-pressed')).toBe('true');
  await t.score('calm', 100);
  expect(t.frame().src).toContain('channel=wild');
});

it('explains what to do when nothing is watched', async () => {
  const t = await setup([]);
  expect(t.el.querySelector('iframe')).toBeNull();
  expect(t.el.textContent).toContain('No stream is being watched');
});
