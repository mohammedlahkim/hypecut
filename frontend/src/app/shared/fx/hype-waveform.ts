import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';

import { browserMotionEnv, shouldAnimate } from '../../core/fx/frame-gate';
import { waveformLevel, wavePoint } from '../../core/fx/waveform';

interface Ring {
  born: number;
  lime: boolean;
}

const FRAME_MS = 1000 / 60;
const RING_MS = 1600;
const BURST_MS = 2400;

/**
 * The live hype waveform: an oscilloscope of the chat. Its swing follows the real hype score, every new score
 * sends an energy pulse across it, and a new highlight flashes it acid lime. Decorative: the numbers next to it
 * carry the information for screen readers.
 */
@Component({
  selector: 'hc-hype-waveform',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  template: `<canvas #canvas></canvas>`,
  styles: `
    :host {
      position: relative;
      display: block;
      height: 96px;
      pointer-events: none;
    }
    canvas {
      display: block;
      width: 100%;
      height: 100%;
    }
  `,
})
export class HypeWaveform {
  readonly score = input<number | null>(null);
  /** Time of the latest highlight; a change means a new one was just detected. */
  readonly highlightAt = input<string | null>(null);
  /** true = one still frame, false = animate, null = decide from the browser. */
  readonly still = input<boolean | null>(null);

  /** Number of score pulses and highlight bursts so far (also read by tests). */
  readonly pulses = signal(0);
  readonly bursts = signal(0);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private ctx: CanvasRenderingContext2D | null = null;
  private width = 0;
  private height = 0;
  private level = waveformLevel(null);
  private rings: Ring[] = [];
  private burstAt = -Infinity;
  private time = 0;
  private frame = 0;

  constructor() {
    let firstScore = true;
    let lastHighlight: string | null | undefined;

    effect(() => {
      const score = this.score();
      untracked(() => {
        if (!firstScore) {
          this.pulses.update((n) => n + 1);
          // pulses only exist in motion: in a still frame they could never fade out
          if (this.frame) this.rings.push({ born: this.time, lime: false });
        }
        firstScore = false;
        if (score === null) return;
        this.redrawIfStill();
      });
    });

    effect(() => {
      const at = this.highlightAt();
      untracked(() => {
        if (lastHighlight !== undefined && at !== null && at !== lastHighlight) {
          this.bursts.update((n) => n + 1);
          if (this.frame) {
            this.burstAt = this.time;
            this.rings.push({ born: this.time, lime: true });
          }
        }
        lastHighlight = at;
      });
    });

    const cleanups: (() => void)[] = [];
    inject(DestroyRef).onDestroy(() => {
      cancelAnimationFrame(this.frame);
      cleanups.forEach((c) => c());
    });

    afterNextRender(() => {
      this.ctx = this.canvas().nativeElement.getContext('2d');
      this.resize();
      if (typeof ResizeObserver === 'function') {
        const ro = new ResizeObserver(() => {
          this.resize();
          this.redrawIfStill();
        });
        ro.observe(this.host);
        cleanups.push(() => ro.disconnect());
      }
      const onVisibility = () => this.sync();
      document.addEventListener('visibilitychange', onVisibility);
      cleanups.push(() => document.removeEventListener('visibilitychange', onVisibility));
      this.draw();
      this.sync();
    });
  }

  private animate(): boolean {
    const still = this.still();
    return still === null ? shouldAnimate(browserMotionEnv()) : !still && !document.hidden;
  }

  private sync(): void {
    cancelAnimationFrame(this.frame);
    this.frame = 0;
    if (!this.animate()) {
      this.draw();
      return;
    }
    let last = performance.now();
    const tick = (now: number) => {
      this.frame = requestAnimationFrame(tick);
      const dt = Math.min(now - last, 50);
      if (dt < FRAME_MS - 1) return;
      last = now;
      this.time += dt;
      this.draw();
    };
    this.frame = requestAnimationFrame(tick);
  }

  private redrawIfStill(): void {
    if (!this.frame) this.draw();
  }

  private resize(): void {
    const dpr = Math.min(typeof devicePixelRatio === 'number' ? devicePixelRatio : 1, 2);
    this.width = this.host.clientWidth;
    this.height = this.host.clientHeight;
    const c = this.canvas().nativeElement;
    c.width = Math.max(1, Math.round(this.width * dpr));
    c.height = Math.max(1, Math.round(this.height * dpr));
    this.ctx?.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  private draw(): void {
    const ctx = this.ctx;
    if (!ctx || this.width <= 0) return;
    const w = this.width;
    const h = this.height;
    const mid = h / 2;
    const animated = this.frame !== 0;

    // ease toward the target swing, so a new score swells instead of jumping
    const target = waveformLevel(this.score());
    this.level = animated ? this.level + (target - this.level) * 0.06 : target;
    const burst = Math.max(0, 1 - (this.time - this.burstAt) / BURST_MS);

    ctx.clearRect(0, 0, w, h);
    ctx.globalCompositeOperation = 'lighter';

    // three traces: violet body, cyan echo, lime when hot or bursting
    const traces = [
      { color: '185, 140, 255', seed: 1, width: 2, alpha: 0.95, gain: 1 },
      { color: '34, 225, 255', seed: 4, width: 1.25, alpha: 0.55, gain: 0.7 },
      { color: '198, 255, 61', seed: 7, width: 1.5, alpha: Math.max(burst, this.level > 0.6 ? (this.level - 0.6) * 2 : 0), gain: 0.85 },
    ];
    const samples = Math.max(40, Math.round(w / 4));
    for (const tr of traces) {
      if (tr.alpha <= 0.01) continue;
      ctx.beginPath();
      for (let i = 0; i <= samples; i++) {
        const x = (i / samples) * w;
        // taper the ends so the wave floats in the middle of the strip
        const edge = Math.sin((i / samples) * Math.PI);
        const amp = Math.min(1, this.level + burst * 0.4) * tr.gain;
        const y = mid - wavePoint(i, this.time, amp, tr.seed) * (mid - 6) * edge;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.strokeStyle = `rgba(${tr.color}, ${tr.alpha.toFixed(3)})`;
      ctx.lineWidth = tr.width;
      ctx.shadowColor = `rgba(${tr.color}, 0.9)`;
      ctx.shadowBlur = 10;
      ctx.stroke();
    }
    ctx.shadowBlur = 0;

    // energy pulses: a bright band that sweeps out from the centre on each new score
    this.rings = this.rings.filter((r) => this.time - r.born < RING_MS);
    for (const r of this.rings) {
      const p = (this.time - r.born) / RING_MS;
      const spread = p * (w / 2);
      const a = (1 - p) * (r.lime ? 0.9 : 0.45);
      const color = r.lime ? '198, 255, 61' : '155, 92, 255';
      for (const x of [w / 2 - spread, w / 2 + spread]) {
        const g = ctx.createLinearGradient(x - 24, 0, x + 24, 0);
        g.addColorStop(0, `rgba(${color}, 0)`);
        g.addColorStop(0.5, `rgba(${color}, ${a.toFixed(3)})`);
        g.addColorStop(1, `rgba(${color}, 0)`);
        ctx.fillStyle = g;
        ctx.fillRect(x - 24, 0, 48, h);
      }
    }
    ctx.globalCompositeOperation = 'source-over';
  }
}
