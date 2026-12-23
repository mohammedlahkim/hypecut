import { signal } from '@angular/core';
import { ServerFeatures } from '../../core/server-features';
import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/auth/auth.service';
import { NEVER, of, Observable, Subject, throwError } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ClipsApi } from '../../core/api/clips-api';
import { HypeLive } from '../../core/api/hype-live';
import { MomentAction, Stream } from '../../core/api/models';
import { StreamsApi } from '../../core/api/streams-api';
import { ClipRecorder } from '../../core/recorder/clip-recorder';
import { clipsMoment } from '../../core/recorder/moment-action';
import { HypeChart } from '../../shared/hype-chart/hype-chart';
import { StreamDashboard } from './stream-dashboard';

const stream = (obsAutoClip: boolean, momentAction: MomentAction = 'VIDEO'): Stream => ({
  id: 's1',
  platform: 'KICK',
  sourceType: 'LIVE',
  externalId: 'me',
  title: null,
  createdAt: '2026-12-18T10:00:00Z',
  updatedAt: '2026-12-18T10:00:00Z',
  recordingVideo: null,
  recordingStartedAt: null,
  obsAutoClip,
  momentAction,
});

async function setup(obsAutoClip: boolean, startMonitoring: () => Observable<{ active: boolean }> = () => of({ active: true })) {
  const setObsAutoClip = vi.fn((_id: string, enabled: boolean) => of(stream(enabled)));
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      {
        provide: StreamsApi,
        useValue: {
          get: () => of(stream(obsAutoClip)),
          monitoringStatus: () => of({ active: false }),
          highlights: () => of([]),
          tuning: () => of({ score: 50, ratings: 0 }),
          setObsAutoClip,
          startMonitoring,
        },
      },
      { provide: ServerFeatures, useValue: { localVideos: signal(true), keepClipsDays: signal(0) } },
      { provide: AuthService, useValue: { refresh: () => of(null) } },
      { provide: ClipsApi, useValue: { listForStream: () => of([]) } },
      { provide: HypeLive, useValue: { connect: () => NEVER } },
    ],
  });
  const fixture = TestBed.createComponent(StreamDashboard);
  fixture.componentRef.setInput('id', 's1');
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
  const el = fixture.nativeElement as HTMLElement;
  const toggle = () => el.querySelector<HTMLInputElement>('.obs-auto input[type="checkbox"]')!;
  return { fixture, el, toggle, setObsAutoClip };
}

describe('StreamDashboard: free tries', () => {
  it('sends the user to the plans when the free tries are used', async () => {
    const noTries = () => throwError(() => new HttpErrorResponse({ status: 402, error: { detail: 'Your 15 free tries are used.' } }));
    const { el, fixture } = await setup(false, noTries);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    el.querySelector<HTMLButtonElement>('[data-action="monitor"]')!.click();
    fixture.detectChanges();

    expect(navigate).toHaveBeenCalledWith(['/pricing'], { queryParams: { reason: 'tries' } });
  });
});

describe('StreamDashboard: auto-clip from OBS', () => {
  it('shows the switch off for a stream without auto-clip, on for a stream with it', async () => {
    expect((await setup(false)).toggle().checked).toBe(false);
    TestBed.resetTestingModule();
    expect((await setup(true)).toggle().checked).toBe(true);
  });

  it('saves the choice when the switch is flipped', async () => {
    const { fixture, toggle, setObsAutoClip } = await setup(false);
    toggle().click();
    fixture.detectChanges();
    expect(setObsAutoClip).toHaveBeenCalledWith('s1', true);
    expect(toggle().checked).toBe(true);
  });
});

/** The real chart draws on a canvas, which the test browser does not have. */
@Component({ selector: 'app-hype-chart', template: '' })
class ChartStub {
  readonly points = input<unknown>();
}

describe('StreamDashboard: clip recorder', () => {
  afterEach(() => vi.unstubAllGlobals());

  const moment = { video: new Blob(['x']), startSeconds: 3, durationSeconds: 30 };
  const readyClip = { id: 'c1', highlightId: 'h2', status: 'READY', fileUrl: '/api/clips/c1/file', durationSeconds: 30 };

  async function recorderSetup(options: { supported?: boolean; refuse?: boolean; action?: MomentAction } = {}) {
    const live = new Subject<unknown>();
    const stop = vi.fn();
    let endedByBrowser = () => {};
    const save = vi.fn(() => Promise.resolve(moment));
    const start = vi.fn((_player: Element | null, onEnd: () => void) => {
      endedByBrowser = onEnd;
      return options.refuse
        ? Promise.reject(new DOMException('no', 'NotAllowedError'))
        : Promise.resolve({ hasSound: false, playerOnly: true, save, stop });
    });
    const clipRecording = vi.fn(() => of(readyClip));
    const startMonitoring = vi.fn(() => of({ active: true }));
    const clipNow = vi.fn((): Observable<unknown> => of({ id: 'mine', detectedAt: '2026-12-20T10:01:00Z', hypeScore: 0, manual: true }));
    const setMomentAction = vi.fn((_id: string, action: MomentAction): Observable<Stream> => of(stream(false, action)));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: StreamsApi,
          useValue: {
            get: () => of(stream(false, options.action)),
            monitoringStatus: () => of({ active: false }),
            highlights: () =>
              of(['h1', 'h2'].map((id) => ({ id, detectedAt: '2026-12-20T10:00:00Z', hypeScore: 80, messages: 50, avgMessages: 10, uniqueChatters: 30 }))),
            tuning: () => of({ score: 50, ratings: 0 }),
            startMonitoring,
            clipNow,
            setMomentAction,
          },
        },
        { provide: ServerFeatures, useValue: { localVideos: signal(true), keepClipsDays: signal(0) } },
        { provide: AuthService, useValue: { refresh: () => of(null) } },
        { provide: ClipsApi, useValue: { listForStream: () => of([]), clipRecording } },
        { provide: HypeLive, useValue: { connect: () => live } },
        { provide: ClipRecorder, useValue: { supported: options.supported ?? true, start } },
      ],
    });
    TestBed.overrideComponent(StreamDashboard, { remove: { imports: [HypeChart] }, add: { imports: [ChartStub] } });
    vi.stubGlobal('matchMedia', () => ({ matches: true }));
    const fixture = TestBed.createComponent(StreamDashboard);
    fixture.componentRef.setInput('id', 's1');
    const settle = async () => {
      await fixture.whenStable();
      fixture.detectChanges();
    };
    fixture.detectChanges();
    await settle();
    const el = fixture.nativeElement as HTMLElement;
    const button = () => el.querySelector<HTMLButtonElement>('[data-action="record"]')!;
    const highlight = () => live.next({ type: 'hype', result: { score: 80, highlight: true, at: '2026-12-20T10:00:00Z' } });
    return { fixture, el, button, settle, highlight, start, stop, save, clipRecording, startMonitoring, clipNow, setMomentAction, browserStop: () => endedByBrowser() };
  }

  it('films the player and starts watching the chat', async () => {
    const t = await recorderSetup();
    t.button().click();
    await t.settle();
    // the inside of the frame: its border and shadow would be filmed as black edges
    expect(t.start.mock.calls[0][0]).toBe(t.el.querySelector('.player > .film'));
    expect(t.startMonitoring).toHaveBeenCalled();
    expect(t.button().textContent).toContain('Stop recording');
    expect(t.el.querySelector('.recorder')?.textContent).toContain('No sound');
  });

  it('keeps the Stop button above the player, which sticks to the screen and would cover it', async () => {
    const t = await recorderSetup();
    t.button().click();
    await t.settle();
    const player = t.el.querySelector('.player.filmed')!;
    expect(t.button().compareDocumentPosition(player) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('sends the filmed moment of a new highlight and shows its clip', async () => {
    const t = await recorderSetup();
    t.button().click();
    await t.settle();
    t.highlight();
    await t.settle();
    await t.settle();
    expect(t.clipRecording).toHaveBeenCalledWith('h2', moment); // the newest highlight
    expect(t.el.querySelector('.recorder')?.textContent).toContain('1 clip so far');
    expect(t.el.querySelector('.timeline')?.textContent).toContain('Play clip');
  });

  it('sends nothing while not recording', async () => {
    const t = await recorderSetup();
    t.highlight();
    await t.settle();
    expect(t.clipRecording).not.toHaveBeenCalled();
  });

  it('follows the choice: a moment under 75 is not big, and Don\'t clip saves nothing', async () => {
    for (const [action, sent] of [['NONE', 0], ['BIG', 1], ['SAVE', 1]] as const) {
      const t = await recorderSetup({ action }); // the highlight scores 80
      t.button().click();
      await t.settle();
      t.highlight();
      await t.settle();
      expect(t.clipRecording, action).toHaveBeenCalledTimes(sent);
      TestBed.resetTestingModule();
    }
    expect(clipsMoment('BIG', 74)).toBe(false);
    expect(clipsMoment('BIG', 75)).toBe(true);
  });

  it('Clip now sends the 30 seconds before the click, whatever the choice', async () => {
    const t = await recorderSetup({ action: 'NONE' });
    t.button().click();
    await t.settle();
    const now = t.el.querySelector<HTMLButtonElement>('[data-action="clip-now"]')!;
    now.click();
    now.click(); // a double click is one moment
    await t.settle();
    await t.settle();
    expect(t.save).toHaveBeenCalledExactlyOnceWith(expect.any(Number), 30, 0);
    expect(t.clipNow).toHaveBeenCalledExactlyOnceWith('s1', true);
    expect(t.clipRecording).toHaveBeenCalledWith('mine', moment);
    expect(t.el.querySelector('[data-manual]')?.textContent).toContain('You');
  });

  it('Clip now says what to turn on when nothing is recording', async () => {
    const t = await recorderSetup();
    t.clipNow.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409, error: { detail: 'Press Record this stream first.' } })));
    const now = t.el.querySelector<HTMLButtonElement>('[data-action="clip-now"]')!;
    now.click();
    await t.settle();
    expect(t.clipNow).toHaveBeenCalledWith('s1', false);
    expect(t.el.querySelector('p.error')?.textContent).toContain('Press Record this stream first.');
    expect(now.disabled).toBe(false);
  });

  it('saves the choice, and goes back to the old one when that fails', async () => {
    const t = await recorderSetup();
    const radio = (v: string) => t.el.querySelector<HTMLInputElement>(`input[value="${v}"]`)!;
    expect(radio('VIDEO').checked).toBe(true);
    radio('SAVE').click();
    await t.settle();
    expect(t.setMomentAction).toHaveBeenCalledWith('s1', 'SAVE');
    expect(radio('SAVE').checked).toBe(true);

    const answer = new Subject<Stream>();
    t.setMomentAction.mockReturnValue(answer);
    radio('NONE').click();
    await t.settle();
    answer.error(new HttpErrorResponse({ status: 500 }));
    await t.settle();
    expect(radio('SAVE').checked).toBe(true);
  });

  it('says nothing and stays off when the user refuses to share', async () => {
    const t = await recorderSetup({ refuse: true });
    t.button().click();
    await t.settle();
    expect(t.startMonitoring).not.toHaveBeenCalled();
    expect(t.el.querySelector('p.error')).toBeNull();
    expect(t.button().textContent).toContain('Record this stream');
  });

  it('turns off when sharing is stopped from the browser, and when the page is left', async () => {
    const t = await recorderSetup();
    t.button().click();
    await t.settle();
    t.browserStop();
    await t.settle();
    expect(t.button().textContent).toContain('Record this stream');

    t.button().click();
    await t.settle();
    t.fixture.destroy();
    expect(t.stop).toHaveBeenCalled();
  });

  it('explains which browser to use when this one cannot record', async () => {
    const t = await recorderSetup({ supported: false });
    expect(t.button().disabled).toBe(true);
    expect(t.el.querySelector('.recorder')?.textContent).toContain('Chrome or Edge');
  });
});
