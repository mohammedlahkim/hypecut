import { Component, ElementRef, signal, viewChild } from '@angular/core';

/** Where each part of the video starts, in seconds (printed by scripts/explainer/render.mjs). */
export const CHAPTERS = [
  { title: 'How it finds the moments', from: 9 },
  { title: 'For clippers', from: 23.8 },
  { title: 'For streamers', from: 40.8 },
  { title: 'Edit and post', from: 53.3 },
  { title: 'Other tools', from: 69.3 },
  { title: 'The limits', from: 80.3 },
];

/** The video that explains HYPECLUTCH. The voice is optional: everything is also written on the picture. */
@Component({
  selector: 'hc-home-explainer',
  templateUrl: './explainer.html',
  styleUrl: './explainer.scss',
})
export class HomeExplainer {
  private readonly video = viewChild.required<ElementRef<HTMLVideoElement>>('video');

  protected readonly chapters = CHAPTERS;
  /** The part on screen, -1 before the first one. */
  protected readonly current = signal(-1);

  protected onTime(seconds: number): void {
    this.current.set(CHAPTERS.filter((chapter) => chapter.from <= seconds + 0.05).length - 1);
  }

  protected goTo(seconds: number): void {
    const video = this.video().nativeElement;
    video.currentTime = seconds + 0.5; // after the cut between two parts, before the voice
    this.onTime(seconds);
    void video.play()?.catch(() => undefined); // the browser can refuse: the picture is at the right place anyway
  }

  protected clock(seconds: number): string {
    return `${Math.floor(seconds / 60)}:${String(Math.floor(seconds % 60)).padStart(2, '0')}`;
  }
}
