import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ClipsApi } from '../../core/api/clips-api';
import { VerticalClip, VerticalRequest } from '../../core/api/models';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { VerticalEditor } from './vertical-editor';

const ready: VerticalClip = {
  clipId: 'c1',
  status: 'READY',
  error: null,
  note: null,
  layout: { mode: 'CROP', cropX: 0.5, camX: 0, camY: 0, camWidth: 0.25 },
  hook: 'No way!',
  captionsOn: true,
  lines: [
    { start: 0, end: 2, text: 'Watch this' },
    { start: 2, end: 3, text: 'No way' },
  ],
  fileUrl: '/api/clips/c1/vertical/file?v=1',
  channel: true,
  trimStart: 0,
  trimEnd: null,
  look: { style: 'CLASSIC', color: 'GREEN', position: 'BOTTOM' },
};

describe('VerticalEditor', () => {
  beforeEach(() => vi.stubGlobal('requestAnimationFrame', () => 1));
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  function setup(...answers: VerticalClip[]) {
    const first = answers[0];
    const vertical = () => of(answers.length > 1 ? answers.shift()! : answers[0]);
    const saveVertical = vi.fn((_id: string, request: VerticalRequest) =>
      of<VerticalClip>({ ...first, ...request, status: 'PENDING', fileUrl: null }),
    );
    const clip = { id: 'c1', status: 'READY', fileUrl: '/api/clips/c1/file', durationSeconds: 30 };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: ClipsApi, useValue: { get: () => of(clip), vertical, saveVertical } }],
    });
    const fixture = TestBed.createComponent(VerticalEditor);
    fixture.componentRef.setInput('id', 'c1');
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const type = (name: string, value: string) => {
      const input = el.querySelector<HTMLInputElement>(`input[name="${name}"]`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    const click = (selector: string) => {
      el.querySelector<HTMLElement>(selector)!.click();
      fixture.detectChanges();
    };
    return { el, fixture, type, click, saveVertical, button: () => el.querySelector<HTMLButtonElement>('.save')! };
  }

  it('shows the finished video, with a download link', () => {
    const t = setup(ready);
    expect(t.el.querySelector('video.phone')?.getAttribute('src')).toBe(ready.fileUrl);
    expect(t.el.querySelector('a[href*="download"]')).not.toBeNull();
    expect(t.button().disabled).toBe(true); // nothing to save
  });

  it('previews a change at once and sends it with the corrected captions', () => {
    const t = setup(ready);
    t.type('hook', 'My title');
    t.type('line0', 'Watch that');
    expect(t.el.querySelector('canvas')).not.toBeNull();
    expect(t.el.querySelector('.hook')?.textContent).toBe('My title');
    expect(t.el.querySelector('.caption')?.textContent?.trim()).toBe('Watch that');
    expect(t.el.querySelector('a[href*="download"]')).toBeNull(); // the file does not have the change yet

    t.click('.save');
    expect(t.saveVertical).toHaveBeenCalledWith(
      'c1',
      expect.objectContaining({
        hook: 'My title',
        lines: [{ start: 0, end: 2, text: 'Watch that' }, ready.lines![1]],
        forChannel: false,
      }),
    );
    expect(t.el.querySelector('[role="status"]')?.textContent).toContain('Making the video');
  });

  it('cuts the start and the end, and moves the texts with them', () => {
    const t = setup(ready);
    t.type('trimEnd', '12');
    t.type('trimStart', '2');
    expect(t.el.querySelector('.trim-length')?.textContent).toContain('10.0 s');
    expect(t.el.querySelector('.hook')?.textContent).toBe('No way!'); // shown from the new start
    expect(t.el.querySelectorAll('.lines .cut').length).toBe(1); // "Watch this" is before it
    t.click('.save');
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ trimStart: 2, trimEnd: 12, lines: ready.lines });
  });

  it('keeps at least one second, and can go back to the whole clip', () => {
    const t = setup({ ...ready, trimStart: 5, trimEnd: 10 });
    const value = (name: string) => t.el.querySelector<HTMLInputElement>(`input[name="${name}"]`)!.value;
    t.type('trimStart', '20');
    expect(value('trimStart')).toBe('9');
    t.type('trimEnd', '3');
    expect(value('trimEnd')).toBe('10');
    t.click('.trim-reset');
    t.click('.save');
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ trimStart: 0, trimEnd: null });
  });

  it('lights the spoken word, in the chosen style', () => {
    const t = setup({ ...ready, lines: [{ start: 0, end: 2, text: 'Watch this', words: [0, 1] }] });
    t.click('input[value="POP"]');
    t.click('input[value="RED"]');
    expect(t.el.querySelector('.caption .on')?.textContent).toBe('Watch');
    expect(t.el.querySelector('.caption')?.textContent?.trim()).toBe('Watch this');
    expect(t.el.querySelector('.guessed')).toBeNull();
    t.click('.save');
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ look: { style: 'POP', color: 'RED', position: 'BOTTOM' }, listenAgain: false });
  });

  it('listens again to old captions, only after a yes', async () => {
    const t = setup(ready);
    expect(t.el.querySelector('.listen')).toBeNull();
    t.click('input[value="BOX"]');
    const confirm = TestBed.inject(ConfirmService);
    t.click('.listen');
    confirm.answer(false);
    await Promise.resolve();
    expect(t.saveVertical).not.toHaveBeenCalled();
    t.click('.listen');
    confirm.answer(true);
    await vi.waitFor(() => expect(t.saveVertical).toHaveBeenCalled());
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ listenAgain: true, look: { style: 'BOX' } });
  });

  it('offers the camera layout and keeps it for the channel', () => {
    const t = setup(ready);
    expect(t.el.querySelector('.box.camera')).toBeNull();
    t.click('input[value="FACECAM"]');
    expect(t.el.querySelector('.box.camera')).not.toBeNull();
    t.click('input[name="forChannel"]');
    t.click('.save');
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ forChannel: true, layout: { mode: 'FACECAM' } });
  });

  it('waits for the video and then shows it', async () => {
    vi.useFakeTimers();
    const t = setup({ ...ready, status: 'PROCESSING', fileUrl: null, lines: null, hook: null }, ready);
    expect(t.el.querySelector('fieldset')?.disabled).toBe(true);
    await vi.advanceTimersByTimeAsync(1600);
    t.fixture.detectChanges();
    expect(t.el.querySelector('video.phone')).not.toBeNull();
    expect(t.el.querySelectorAll('.lines li').length).toBe(2);
  });

  it('says why captions are missing and lets the user try again', () => {
    const t = setup({ ...ready, note: 'No captions: the speech model is missing.', lines: null });
    expect(t.el.querySelector('.note')?.textContent).toContain('speech model');
    expect(t.button().disabled).toBe(false);
  });

  it('can make the first vertical version of an old clip', () => {
    const t = setup({ ...ready, status: null, lines: null, hook: null, fileUrl: null, channel: false });
    expect(t.button().textContent).toContain('Make the video');
    expect(t.el.querySelector('input[name="forChannel"]')).toBeNull();
    t.click('.save');
    expect(t.saveVertical.mock.calls[0][1]).toMatchObject({ hook: null, lines: null });
  });
});
