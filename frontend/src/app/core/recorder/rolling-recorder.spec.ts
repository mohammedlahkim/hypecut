import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { RollingRecorder } from './rolling-recorder';

/** A MediaRecorder that gives one chunk per second, like the real one started with start(1000). */
class FakeMediaRecorder extends EventTarget {
  static all: FakeMediaRecorder[] = [];
  static isTypeSupported = () => true;
  state: 'inactive' | 'recording' = 'inactive';
  private timer: ReturnType<typeof setInterval> | undefined;
  readonly name = String.fromCharCode(65 + (FakeMediaRecorder.all.length % 26));

  constructor() {
    super();
    FakeMediaRecorder.all.push(this);
  }
  start(slice: number) {
    this.state = 'recording';
    this.dispatchEvent(new Event('start'));
    this.timer = setInterval(() => this.chunk(), slice);
  }
  stop() {
    if (this.state === 'inactive') throw new Error('already stopped');
    clearInterval(this.timer);
    this.state = 'inactive';
    this.chunk();
    this.dispatchEvent(new Event('stop'));
  }
  private chunk() {
    this.dispatchEvent(Object.assign(new Event('dataavailable'), { data: new Blob([this.name]) }));
  }
}

const seconds = (n: number) => vi.advanceTimersByTimeAsync(n * 1000);

describe('RollingRecorder', () => {
  let recorder: RollingRecorder;

  beforeEach(() => {
    vi.useFakeTimers();
    FakeMediaRecorder.all = [];
    vi.stubGlobal('MediaRecorder', FakeMediaRecorder);
    recorder = new RollingRecorder({} as MediaStream);
  });

  afterEach(() => {
    recorder.stop();
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('gives the 25 s before the moment and the 5 s after it', async () => {
    await seconds(30);
    const saved = recorder.save();
    await seconds(7);

    const moment = (await saved)!;
    expect(moment.startSeconds).toBeCloseTo(5, 1);
    expect(moment.durationSeconds).toBeCloseTo(30, 1);
    expect(moment.video.type).toBe('video/webm'); // no codec list: the server only wants the type
    expect(moment.video.size).toBeGreaterThanOrEqual(35);
  });

  it('always has the whole moment, however long it has been recording', async () => {
    await seconds(40);
    for (let i = 0; i < 25; i++) {
      await seconds(13.3); // not a multiple of the rotation: lands everywhere in it
      const saved = recorder.save();
      await seconds(7);
      const moment = (await saved)!;
      expect(moment.durationSeconds).toBeCloseTo(30, 1);
      expect(moment.video.size).toBeGreaterThanOrEqual(moment.startSeconds + 30);
    }
  });

  it('forgets the past: never more than two recordings, never longer than about 80 s', async () => {
    await seconds(3600);
    expect(FakeMediaRecorder.all.filter((r) => r.state === 'recording').length).toBeLessThanOrEqual(2);
    const saved = recorder.save();
    await seconds(7);
    expect((await saved)!.video.size).toBeLessThan(85);
  });

  it('gives a shorter clip when the recording has just started', async () => {
    await seconds(4);
    const saved = recorder.save();
    await seconds(7);
    const moment = (await saved)!;
    expect(moment.startSeconds).toBe(0);
    expect(moment.durationSeconds).toBeCloseTo(9, 1);
  });

  it('keeps the moment when the recording stops before its last 5 seconds', async () => {
    await seconds(30);
    const saved = recorder.save();
    await seconds(2);
    recorder.stop();
    const moment = (await saved)!;
    expect(moment.durationSeconds).toBeCloseTo(27, 1);
    expect(FakeMediaRecorder.all.every((r) => r.state === 'inactive')).toBe(true);
  });

  it('gives the 30 s before a click, almost at once', async () => {
    await seconds(60);
    const saved = recorder.save(performance.now(), 30, 0);
    await seconds(1.1);
    expect((await saved)!.durationSeconds).toBeCloseTo(30, 1);
  });

  it('gives nothing once stopped', async () => {
    await seconds(30);
    recorder.stop();
    expect(await recorder.save()).toBeNull();
  });
});
