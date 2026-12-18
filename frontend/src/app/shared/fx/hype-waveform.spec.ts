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
