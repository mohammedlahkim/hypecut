import { ComponentFixture, TestBed } from '@angular/core/testing';

import { HypeWaveform } from './hype-waveform';

describe('HypeWaveform', () => {
  let fixture: ComponentFixture<HypeWaveform>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HypeWaveform] }).compileComponents();
    fixture = TestBed.createComponent(HypeWaveform);
    fixture.componentRef.setInput('still', true);
  });

  it('is decorative: a hidden canvas', async () => {
    fixture.componentRef.setInput('score', 40);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.getAttribute('aria-hidden')).toBe('true');
    expect(fixture.nativeElement.querySelector('canvas')).toBeTruthy();
  });

  it('does not burst for the highlight that was already there on load', async () => {
    fixture.componentRef.setInput('highlightAt', '2026-12-18T10:00:00Z');
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.componentInstance.bursts()).toBe(0);
  });

  it('bursts once for each new highlight', async () => {
    fixture.componentRef.setInput('highlightAt', null);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.componentRef.setInput('highlightAt', '2026-12-18T10:00:00Z');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.componentRef.setInput('highlightAt', '2026-12-18T10:00:30Z');
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.componentInstance.bursts()).toBe(2);
  });

  it('pulses on every new score', async () => {
    fixture.componentRef.setInput('score', 10);
    fixture.detectChanges();
    await fixture.whenStable();
    const before = fixture.componentInstance.pulses();
    fixture.componentRef.setInput('score', 30);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.componentInstance.pulses()).toBe(before + 1);
  });
});

describe('HypeWaveform drawing in a still frame', () => {
  it('shows no lasting flash or pulse bands when motion is off', async () => {
    const calls = { stroke: 0, gradient: 0 };
    const ctx = new Proxy(
      {},
      {
        get: (_t, key: string) => (..._a: unknown[]) => {
          if (key === 'stroke') calls.stroke++;
          if (key === 'createLinearGradient') {
            calls.gradient++;
            return { addColorStop: () => {} };
          }
          return undefined;
        },
        set: () => true,
      },
    );
    const { vi } = await import('vitest');
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(ctx as never);
    await TestBed.configureTestingModule({ imports: [HypeWaveform] }).compileComponents();
    const fixture = TestBed.createComponent(HypeWaveform);
    Object.defineProperty(fixture.nativeElement, 'clientWidth', { value: 600 });
    Object.defineProperty(fixture.nativeElement, 'clientHeight', { value: 96 });
    fixture.componentRef.setInput('still', true);
    fixture.componentRef.setInput('score', 5);
    fixture.componentRef.setInput('highlightAt', null);
    fixture.detectChanges();
    await fixture.whenStable();

    for (const [score, at] of [[20, null], [60, '2026-12-18T10:00:00Z'], [10, '2026-12-18T10:00:00Z']] as const) {
      fixture.componentRef.setInput('score', score);
      fixture.componentRef.setInput('highlightAt', at);
      fixture.detectChanges();
      await fixture.whenStable();
    }
    calls.stroke = 0;
    calls.gradient = 0;
    fixture.componentRef.setInput('score', 12);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(calls.gradient).toBe(0); // no pulse bands stuck in the frame
    expect(calls.stroke).toBe(2); // violet + cyan only: no lime flash at a calm score
    vi.restoreAllMocks();
  });
});
