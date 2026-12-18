import { Component, computed, input } from '@angular/core';

import { downsample, findHighlights, hypePath, HypePoint, SAMPLE_STREAM } from './sample-stream';

let nextId = 0;
const W = 1200;
const H = 300;

/**
 * The sample stream's hype curve, drawn in one stroke. Highlights sit on it as dots.
 * - still: no drawing animation (reduced motion, tests, print).
 * - playhead (0-1): a vertical line moves across; highlights behind it light up. null = no playhead, all lit.
 */
@Component({
  selector: 'hc-hype-line',
  template: `
    <svg [attr.viewBox]="'0 0 ' + W + ' ' + H" preserveAspectRatio="none" [attr.data-state]="still() ? 'still' : 'draw'"
         role="img" [attr.aria-label]="label()">
      <defs>
        <!-- the signal: steel at calm heights, acid green above, orange then red alert at the peaks -->
        <linearGradient [attr.id]="gradId" gradientUnits="userSpaceOnUse" x1="0" [attr.y1]="H" x2="0" y2="0">
          <stop offset="0" stop-color="#7d857b" />
          <stop offset="0.42" stop-color="#b4ff1f" />
          <stop offset="0.66" stop-color="#ff7a1a" />
          <stop offset="1" stop-color="#ff3d33" />
        </linearGradient>
      </defs>
      <path class="area" [attr.d]="area()" />
      <line class="threshold" x1="0" [attr.x2]="W" [attr.y1]="H / 2" [attr.y2]="H / 2" />
      @if (playhead() === null) {
        <path class="line" [attr.d]="path()" pathLength="1" [attr.stroke]="stroke" />
      } @else {
        <!-- With a playhead: the stream ahead is dim, the part already played carries the energy. -->
        <clipPath [attr.id]="clipId">
          <rect x="0" y="-10" [attr.width]="playhead()! * W" [attr.height]="H + 20" />
        </clipPath>
        <path class="line ahead" [attr.d]="path()" />
        <path class="area played" [attr.d]="area()" [attr.clip-path]="'url(#' + clipId + ')'" />
        <path class="line played" [attr.d]="path()" [attr.stroke]="stroke" [attr.clip-path]="'url(#' + clipId + ')'" />
      }
    </svg>
    <span class="threshold-label">Highlight line · 50</span>
    @if (playhead() !== null) {
      <span class="playhead" [style.left.%]="playhead()! * 100"></span>
    }
    @for (h of highlights(); track h.seconds; let i = $index) {
      <span class="dot" data-highlight [class.lit]="isLit(h)" [style.left.%]="x(h)" [style.top.%]="100 - h.score"
            [style.--i]="i"></span>
    }
  `,
  styleUrl: './hype-line.scss',
})
export class HypeLine {
  readonly still = input(false);
  readonly playhead = input<number | null>(null);
  readonly points = input<HypePoint[]>(SAMPLE_STREAM);

  protected readonly W = W;
  private readonly uid = nextId++;
  protected readonly clipId = `hc-played-${this.uid}`;
  protected readonly gradId = `hc-energy-${this.uid}`;
  protected readonly stroke = `url(#${this.gradId})`;
  protected readonly H = H;
  private readonly drawn = computed(() => downsample(this.points(), 300));
  protected readonly path = computed(() => hypePath(this.drawn(), W, H));
  protected readonly area = computed(() => `${this.path()} L${W} ${H} L0 ${H} Z`);
  protected readonly highlights = computed(() => findHighlights(this.points()));
  protected readonly label = computed(
    () => `Hype score of a sample stream over three hours, with ${this.highlights().length} highlights above the line at 50.`,
  );

  private readonly span = computed(() => {
    const p = this.points();
    return { first: p[0].seconds, length: Math.max(p[p.length - 1].seconds - p[0].seconds, 1) };
  });

  protected x(p: HypePoint): number {
    return ((p.seconds - this.span().first) / this.span().length) * 100;
  }

  protected isLit(p: HypePoint): boolean {
    const head = this.playhead();
    return head === null || this.x(p) / 100 <= head;
  }
}
