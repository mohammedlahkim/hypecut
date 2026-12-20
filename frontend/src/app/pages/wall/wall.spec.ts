import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Subject, of } from 'rxjs';
import { describe, expect, it } from 'vitest';

import { LiveEvent, HypeLive } from '../../core/api/hype-live';
import { Highlight, HypeResult, Stream } from '../../core/api/models';
import { StreamsApi } from '../../core/api/streams-api';
import { OverviewData, OverviewDataService } from '../../core/overview/overview-data';
import { Wall } from './wall';

const stream = (id: string, externalId: string, platform: Stream['platform'] = 'KICK'): Stream => ({
  id,
  platform,
  sourceType: 'LIVE',
  externalId,
  title: null,
  createdAt: '2026-12-18T10:00:00Z',
  updatedAt: '2026-12-18T10:00:00Z',
  recordingVideo: null,
  recordingStartedAt: null,
  obsAutoClip: false,
  momentAction: 'VIDEO',
});

const highlight = (streamId: string, at: string): Highlight => ({
  id: 'h-' + at,
  streamId,
  detectedAt: at,
  hypeScore: 60,
  messages: 30,
  avgMessages: 10,
  uniqueChatters: 20,
  avgChatters: 8,
  twitchClipUrl: null,
  twitchClipError: null,
  manual: false,
  reactions: 0,
  clipCalls: 0,
  good: null,
});

const result = (streamId: string, score: number, highlight = false): HypeResult => ({
  streamId,
  channel: 'x',
  at: '2026-12-18T20:00:00Z',
  score,
  messages: 40,
  avgMessages: 12,
  uniqueChatters: 20,
  avgChatters: 8,
  warmingUp: false,
  highlight,
});

async function setup(data: OverviewData) {
  const live = new Subject<LiveEvent>();
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: OverviewDataService, useValue: { load: () => of(data) } },
      { provide: HypeLive, useValue: { connectAll: () => live.asObservable() } },
      { provide: StreamsApi, useValue: { get: (id: string) => of(stream(id, 'newcomer', 'TWITCH')) } },
    ],
  });
  const fixture = TestBed.createComponent(Wall);
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
  return { fixture, live, el: fixture.nativeElement as HTMLElement };
}

const watched: OverviewData = {
  streams: [
    { stream: stream('a', 'n3on'), highlights: [highlight('a', '2026-12-18T19:00:00Z')], bestScore: 60, watching: true },
    { stream: stream('b', 'xqc'), highlights: [], bestScore: null, watching: true },
    { stream: stream('c', 'offline'), highlights: [], bestScore: null, watching: false },
  ],
  moments: [],
  clips: [],
};

describe('Wall', () => {
  it('shows one tile per watched stream and none for the others', async () => {
    const { el } = await setup(watched);
    const names = [...el.querySelectorAll('.tile .name')].map((n) => n.textContent?.trim());
    expect(names).toEqual(['n3on', 'xqc']);
  });

  it('shows the live score of a stream as soon as it arrives', async () => {
    const { fixture, live, el } = await setup(watched);
    live.next({ type: 'hype', result: result('b', 42) });
    fixture.detectChanges();
    const tile = el.querySelector('[data-stream="b"]')!;
    expect(tile.querySelector('.score')?.textContent).toContain('42');
    expect(tile.querySelector('polyline')).not.toBeNull();
  });

  it('flashes the tile of a highlight, counts it and announces it to screen readers', async () => {
    const { fixture, live, el } = await setup(watched);
    live.next({ type: 'hype', result: result('a', 82, true) });
    fixture.detectChanges();
    const tile = el.querySelector('[data-stream="a"]')!;
    expect(tile.classList).toContain('flash');
    expect(tile.querySelector('.count')?.textContent).toContain('2');
    expect(el.querySelector('[aria-live="polite"]')?.textContent).toContain('n3on');
  });

  it('adds a tile when a stream starts being watched after the wall opened', async () => {
    const { fixture, live, el } = await setup(watched);
    live.next({ type: 'hype', result: result('z', 15) });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.querySelector('[data-stream="z"] .name')?.textContent).toContain('newcomer');
  });

  it('explains what to do when no stream is being watched', async () => {
    const { el } = await setup({ streams: [watched.streams[2]], moments: [], clips: [] });
    expect(el.querySelector('.tile')).toBeNull();
    expect(el.textContent).toContain('No stream is being watched');
  });
});
