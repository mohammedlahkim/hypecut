import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';

import { browserMotionEnv, particleBudget, shouldAnimate } from '../../core/fx/frame-gate';
import { Particle, flowAngle, spawnParticles, stepParticles } from '../../core/fx/particles';
import { seeded } from '../../core/fx/random';

const FRAME_MS = 1000 / 30; // calm: 30 fps is plenty for slow drifting light
const PARALLAX = 0.035;

/**
 * Calm light field: a handful of large, soft spots of light in the three platforms' colours
 * (Twitch purple, YouTube red, Kick green). They drift very slowly on a gentle flow and shift a little
 * with the pointer (parallax, nearer spots move more). No lines, no glow, nothing pushed around.
 * Decorative only: hidden from screen readers, ignores clicks, stops in hidden tabs and under reduced motion.
 * The host fills its positioned parent; give it a class to place it.
 */
@Component({
  selector: 'hc-particle-field',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true', '[style.--scroll]': 'scroll()' },
  template: `<canvas #canvas aria-hidden="true"></canvas>`,
  styles: `
    :host {
      position: absolute;
      inset: 0;
      display: block;
      overflow: hidden;
      pointer-events: none;
    }
    canvas {
      display: block;
      width: 100%;
      height: 100%;
    }
    :host(.scroll-hue) canvas {
      /* scrolling moves the arena's light from violet toward cyan */
      filter: hue-rotate(calc(var(--scroll, 0) * -95deg));
    }
  `,
})
export class ParticleField {
  /** Light spots per 100x100 px (a 1440x900 screen at 0.06 gets about 8). */
  readonly density = input(0.06);
  /** RGB triplets: Twitch purple, YouTube red, Kick green. */
  readonly colors = input<string[]>(['145, 70, 255', '255, 0, 51', '83, 252, 24']);
  /** true = one still frame, false = animate, null = decide from the browser (reduced motion, hidden tab). */
  readonly still = input<boolean | null>(null);
  readonly seed = input(7);
  /** Track page scroll (0..1) for the hue shift; add class "scroll-hue" to see it. */
  readonly trackScroll = input(false);

  /** true while the animation loop runs. */
  readonly animating = signal(false);
  protected readonly scroll = signal(0);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private ctx: CanvasRenderingContext2D | null = null;
  private particles: Particle[] = [];
  private pointer: { x: number; y: number } | null = null;
  private width = 0;
  private height = 0;
  private frame = 0;
  private last = 0;
  private time = 0;
  private view = { x: 0, y: 0 };

  constructor() {
    const cleanups: (() => void)[] = [];
    inject(DestroyRef).onDestroy(() => {
      this.stop();
      cleanups.forEach((c) => c());
    });

    afterNextRender(() => {
      this.ctx = this.canvas().nativeElement.getContext('2d');
      this.resize();

      const onMove = (e: PointerEvent) => {
        const r = this.host.getBoundingClientRect();
        this.pointer = { x: e.clientX - r.left, y: e.clientY - r.top };
      };
      const onLeave = () => (this.pointer = null);
      const onVisibility = () => this.sync();
      const onScroll = () => {
        const max = document.documentElement.scrollHeight - innerHeight;
        this.scroll.set(max > 0 ? Math.min(1, Math.max(0, scrollY / max)) : 0);
      };
      addEventListener('pointermove', onMove, { passive: true });
      document.addEventListener('pointerleave', onLeave);
      document.addEventListener('visibilitychange', onVisibility);
      cleanups.push(
        () => removeEventListener('pointermove', onMove),
        () => document.removeEventListener('pointerleave', onLeave),
        () => document.removeEventListener('visibilitychange', onVisibility),
      );
      if (this.trackScroll()) {
        addEventListener('scroll', onScroll, { passive: true });
        cleanups.push(() => removeEventListener('scroll', onScroll));
        onScroll();
      }
      if (typeof ResizeObserver === 'function') {
        const ro = new ResizeObserver(() => {
          this.resize();
          if (!this.animating()) this.draw();
        });
        ro.observe(this.host);
        cleanups.push(() => ro.disconnect());
      }

      this.draw();
      this.sync();
    });
  }

  /** Start or stop the loop to match the inputs and the browser state. */
  private sync(): void {
    const still = this.still();
    const run = still === null ? shouldAnimate(browserMotionEnv()) : !still && !document.hidden;
    if (run && !this.animating()) this.start();
    else if (!run) this.stop();
  }

  private start(): void {
    this.animating.set(true);
    this.last = performance.now();
    const tick = (now: number) => {
      const dt = Math.min(now - this.last, 50);
      if (dt >= FRAME_MS - 1) {
        this.last = now;
        this.step(dt);
        this.draw();
      }
      this.frame = requestAnimationFrame(tick);
    };
    this.frame = requestAnimationFrame(tick);
  }

  private stop(): void {
    if (this.frame) cancelAnimationFrame(this.frame);
    this.frame = 0;
    this.animating.set(false);
  }

  private resize(): void {
    const w = this.host.clientWidth;
    const h = this.host.clientHeight;
    if (w === this.width && h === this.height && this.particles.length) return;
    const dpr = Math.min(typeof devicePixelRatio === 'number' ? devicePixelRatio : 1, 2);
    const canvas = this.canvas().nativeElement;
    canvas.width = Math.max(1, Math.round(w * dpr));
    canvas.height = Math.max(1, Math.round(h * dpr));
    this.ctx?.setTransform(dpr, 0, 0, dpr, 0, 0);
    this.width = w;
    this.height = h;
    this.particles = spawnParticles(particleBudget(w, h, this.density()), w, h, seeded(this.seed()));
  }

  private step(dt: number): void {
    this.time += dt;
    const k = dt / 16;
    for (const p of this.particles) {
      const a = flowAngle(p.x, p.y, this.time, this.seed());
      p.vx += Math.cos(a) * 0.0035 * k;
      p.vy += Math.sin(a) * 0.0035 * k;
    }
    // the pointer does not push: it only moves the view a little (see draw)
    stepParticles(this.particles, null, dt, this.width, this.height);
    if (this.pointer) {
      this.view.x += ((this.pointer.x - this.width / 2) * PARALLAX - this.view.x) * 0.04 * k;
      this.view.y += ((this.pointer.y - this.height / 2) * PARALLAX - this.view.y) * 0.04 * k;
    }
  }

  private draw(): void {
    const ctx = this.ctx;
    if (!ctx) return;
    const colors = this.colors();
    const base = Math.min(this.width, this.height);
    ctx.clearRect(0, 0, this.width, this.height);
    this.particles.forEach((p, i) => {
      // life sets size and depth: bigger spots are "nearer" and move more with the pointer
      const r = base * (0.16 + p.life * 0.2);
      const x = p.x + this.view.x * (0.5 + p.life);
      const y = p.y + this.view.y * (0.5 + p.life);
      const rgb = colors[i % colors.length];
      const g = ctx.createRadialGradient(x, y, 0, x, y, r);
      g.addColorStop(0, `rgba(${rgb}, ${(0.07 + p.life * 0.06).toFixed(3)})`);
      g.addColorStop(1, `rgba(${rgb}, 0)`);
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fill();
    });
  }
}
