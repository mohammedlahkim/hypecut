import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NEVER, of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';

import { ClipsApi } from '../../core/api/clips-api';
import { HypeLive } from '../../core/api/hype-live';
import { Stream } from '../../core/api/models';
import { StreamsApi } from '../../core/api/streams-api';
import { StreamDashboard } from './stream-dashboard';

const stream = (obsAutoClip: boolean): Stream => ({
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
});

async function setup(obsAutoClip: boolean) {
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
          setObsAutoClip,
        },
      },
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
