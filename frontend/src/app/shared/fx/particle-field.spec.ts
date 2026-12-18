import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { ParticleField } from './particle-field';

/** A fake 2D context that records how often the field was drawn. */
function fakeContext() {
  const calls = { arc: 0, clearRect: 0 };
  const ctx = new Proxy(
    {},
    {
      get: (_t, key: string) => {
        if (key === 'canvas') return document.createElement('canvas');
        return (..._args: unknown[]) => {
          if (key in calls) calls[key as keyof typeof calls]++;
          if (key === 'createRadialGradient' || key === 'createLinearGradient') return { addColorStop: () => {} };
          return undefined;
        };
      },
      set: () => true,
    },
  );
  return { ctx, calls };
}

describe('ParticleField', () => {
  let fixture: ComponentFixture<ParticleField>;
  let fake: ReturnType<typeof fakeContext>;

  beforeEach(async () => {
    fake = fakeContext();
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue(fake.ctx as never);
    await TestBed.configureTestingModule({ imports: [ParticleField] }).compileComponents();
    fixture = TestBed.createComponent(ParticleField);
    // give the host a size, jsdom has no layout
    Object.defineProperty(fixture.nativeElement, 'clientWidth', { value: 800 });
    Object.defineProperty(fixture.nativeElement, 'clientHeight', { value: 600 });
  });

  beforeEach(() => Object.defineProperty(document, 'hidden', { value: false, configurable: true }));

  afterEach(() => {
    vi.restoreAllMocks();
    delete (document as { hidden?: boolean }).hidden;
  });

  it('renders a decorative canvas hidden from screen readers', async () => {
    fixture.componentRef.setInput('still', true);
    fixture.detectChanges();
    await fixture.whenStable();
    const canvas: HTMLCanvasElement = fixture.nativeElement.querySelector('canvas');
    expect(canvas).toBeTruthy();
    expect(canvas.getAttribute('aria-hidden')).toBe('true');
  });

  it('draws one still frame and starts no animation loop when still', async () => {
    fixture.componentRef.setInput('still', true);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fake.calls.arc).toBeGreaterThan(0);
    expect(fixture.componentInstance.animating()).toBe(false);
  });

  it('starts an animation loop when motion is allowed and the tab is visible', async () => {
    vi.spyOn(window, 'requestAnimationFrame').mockReturnValue(1);
    fixture.componentRef.setInput('still', false);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.componentInstance.animating()).toBe(true);
  });

  it('does not animate in a hidden tab', async () => {
    vi.spyOn(window, 'requestAnimationFrame').mockReturnValue(1);
    Object.defineProperty(document, 'hidden', { value: true, configurable: true });
    fixture.componentRef.setInput('still', false);
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.componentInstance.animating()).toBe(false);
  });

  it('stops the loop when destroyed', async () => {
    vi.spyOn(window, 'requestAnimationFrame').mockReturnValue(7);
    const cancel = vi.spyOn(window, 'cancelAnimationFrame');
    fixture.componentRef.setInput('still', false);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.destroy();
    expect(cancel).toHaveBeenCalledWith(7);
  });
});
