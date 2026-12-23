import { TestBed } from '@angular/core/testing';
import { describe, expect, it, vi } from 'vitest';

import { CHAPTERS, HomeExplainer } from './explainer';

describe('HomeExplainer', () => {
  function setup() {
    const fixture = TestBed.createComponent(HomeExplainer);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const video = el.querySelector('video')!;
    video.play = vi.fn(() => Promise.resolve());
    return { fixture, el, video };
  }

  it('downloads nothing but the picture until someone presses play', () => {
    const { video } = setup();
    expect(video.getAttribute('preload')).toBe('none');
    expect(video.hasAttribute('autoplay')).toBe(false);
    expect(video.hasAttribute('controls')).toBe(true);
  });

  it('jumps to a part of the video', () => {
    const { fixture, el, video } = setup();
    const button = [...el.querySelectorAll<HTMLButtonElement>('.chapters button')].find((b) => b.textContent!.includes('For streamers'))!;
    button.click();
    fixture.detectChanges();
    expect(video.currentTime).toBeCloseTo(41.3);
    expect(video.play).toHaveBeenCalled();
    expect(el.querySelectorAll('[aria-current]').length).toBe(1);
    expect(button.getAttribute('aria-current')).toBe('true');
  });

  it('lists the parts in order', () => {
    const starts = CHAPTERS.map((c) => c.from);
    expect(starts).toEqual([...starts].sort((a, b) => a - b));
  });
});
