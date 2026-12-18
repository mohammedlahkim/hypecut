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

const LINK_DISTANCE = 90;
const FRAME_MS = 1000 / 60;

/**
 * "Crowd Resonance" background (see docs/art/hype-field.md): every particle is one voice in the chat.
 * They drift on a slow flow, part around the pointer, and link to near neighbours with thin lines.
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
  /** Particles per 100x100 px. Homepage 1, dashboard backgrounds lower. */
  readonly density = input(1);
  readonly colors = input<string[]>(['#9b5cff', '#22e1ff', '#c6ff3d']);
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
      p.vx += Math.cos(a) * 0.018 * k;
      p.vy += Math.sin(a) * 0.018 * k;
    }
    stepParticles(this.particles, this.pointer, dt, this.width, this.height);
  }

  private draw(): void {
    const ctx = this.ctx;
    if (!ctx) return;
    const ps = this.particles;
    const colors = this.colors();
    ctx.clearRect(0, 0, this.width, this.height);
    ctx.globalCompositeOperation = 'lighter';

    // links between neighbours close enough to "hear" each other
    ctx.lineWidth = 1;
    for (let i = 0; i < ps.length; i++) {
      for (let j = i + 1; j < ps.length; j++) {
        const dx = ps[i].x - ps[j].x;
        const dy = ps[i].y - ps[j].y;
        const d2 = dx * dx + dy * dy;
        if (d2 < LINK_DISTANCE * LINK_DISTANCE) {
          const a = (1 - Math.sqrt(d2) / LINK_DISTANCE) * 0.22;
          ctx.strokeStyle = `rgba(155, 92, 255, ${a.toFixed(3)})`;
          ctx.beginPath();
          ctx.moveTo(ps[i].x, ps[i].y);
          ctx.lineTo(ps[j].x, ps[j].y);
          ctx.stroke();
        }
      }
    }

    // the voices: a soft halo and a bright core; the closest few burn in the accent colours
    for (let i = 0; i < ps.length; i++) {
      const p = ps[i];
      const color = colors[i % 11 === 0 ? 2 % colors.length : i % 3 === 0 ? 1 % colors.length : 0];
      const r = 0.6 + p.life * 1.5;
      ctx.globalAlpha = 0.12 * p.life;
      ctx.fillStyle = color;
      ctx.beginPath();
      ctx.arc(p.x, p.y, r * 4, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 0.35 + p.life * 0.55;
      ctx.beginPath();
      ctx.arc(p.x, p.y, r, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;
    ctx.globalCompositeOperation = 'source-over';
  }
}
