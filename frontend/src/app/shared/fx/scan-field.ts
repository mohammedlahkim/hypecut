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

const FRAME_MS = 1000 / 30; // a control-room monitor: 30 fps is plenty
const SWEEP_MS = 9000; // one scan pass, top to bottom
const AFTERGLOW_MS = 2600; // how long a target stays lit after the scan passes it
const LOCK_RADIUS = 150; // targets this close to the pointer get bracketed
const ACID = '180, 255, 31';
const ALERT = '255, 122, 26';
const STEEL = '214, 224, 208';

/**
 * "Target Sweep" background (algorithmic art, see docs/art/hype-field.md): the chat as targets on a tactical
 * display. Each target is one voice, drifting slowly. A scan line sweeps the screen top to bottom; every target
 * it crosses lights up acid green, then fades. The pointer is the operator's crosshair: it draws its coordinates
 * and brackets the targets near it, the closest one in alert orange.
 * Decorative only: hidden from screen readers, ignores clicks, stops in hidden tabs and under reduced motion.
 */
@Component({
  selector: 'hc-scan-field',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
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
  `,
})
export class ScanField {
  /** Targets per 100x100 px. */
  readonly density = input(0.22);
  /** 0..1, how strong the whole field draws (dashboards use less). */
  readonly intensity = input(1);
  /** true = one still frame, false = animate, null = decide from the browser (reduced motion, hidden tab). */
  readonly still = input<boolean | null>(null);
  readonly seed = input(7);
  /** Draw the pointer crosshair and its coordinates. */
  readonly crosshair = input(true);

  /** true while the animation loop runs. */
  readonly animating = signal(false);

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private ctx: CanvasRenderingContext2D | null = null;
  private targets: Particle[] = [];
  private lit: Float64Array = new Float64Array(0);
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
        if (!this.animating()) this.draw();
      };
      const onOut = (e: PointerEvent) => {
        if (!e.relatedTarget) this.pointer = null;
      };
      const onUp = (e: PointerEvent) => {
        if (e.pointerType !== 'mouse') this.pointer = null;
      };
      const onVisibility = () => this.sync();
      addEventListener('pointermove', onMove, { passive: true });
      addEventListener('pointerout', onOut, { passive: true });
      addEventListener('pointerup', onUp, { passive: true });
      addEventListener('pointercancel', onUp, { passive: true });
      document.addEventListener('visibilitychange', onVisibility);
      cleanups.push(
        () => removeEventListener('pointermove', onMove),
        () => removeEventListener('pointerout', onOut),
        () => removeEventListener('pointerup', onUp),
        () => removeEventListener('pointercancel', onUp),
        () => document.removeEventListener('visibilitychange', onVisibility),
      );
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
      this.frame = requestAnimationFrame(tick);
      const dt = Math.min(now - this.last, 80);
      if (dt < FRAME_MS - 1) return;
      this.last = now;
      this.step(dt);
      this.draw();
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
    if (w === this.width && h === this.height && this.targets.length) return;
    const dpr = Math.min(typeof devicePixelRatio === 'number' ? devicePixelRatio : 1, 2);
    const canvas = this.canvas().nativeElement;
    canvas.width = Math.max(1, Math.round(w * dpr));
    canvas.height = Math.max(1, Math.round(h * dpr));
    this.ctx?.setTransform(dpr, 0, 0, dpr, 0, 0);
    // a width change re-seeds the field; a height-only change (phone URL bar) keeps the targets where they are
    if (w !== this.width || !this.targets.length) {
      this.targets = spawnParticles(particleBudget(w, h, this.density()), w, h, seeded(this.seed()));
      this.lit = new Float64Array(this.targets.length).fill(-Infinity);
    }
    this.width = w;
    this.height = h;
  }

  private scanY(): number {
    const phase = (this.time % SWEEP_MS) / SWEEP_MS;
    return phase * (this.height + 160) - 80;
  }

  private step(dt: number): void {
    const before = this.scanY();
    this.time += dt;
    const after = this.scanY();
    const k = dt / 16;
    this.targets.forEach((p, i) => {
      const a = flowAngle(p.x, p.y, this.time, this.seed());
      p.vx += Math.cos(a) * 0.004 * k;
      p.vy += Math.sin(a) * 0.004 * k;
      // the scan line crossed this target during the frame: light it
      if (after >= before && p.y >= before && p.y < after) this.lit[i] = this.time;
    });
    stepParticles(this.targets, null, dt, this.width, this.height);
  }

  private draw(): void {
    const ctx = this.ctx;
    if (!ctx) return;
    const w = this.width;
    const h = this.height;
    const k = this.intensity();
    ctx.clearRect(0, 0, w, h);

    // the scan sweep: a soft band trailing a hard 1px line
    if (this.animating()) {
      const y = this.scanY();
      const band = ctx.createLinearGradient(0, y - 140, 0, y);
      band.addColorStop(0, `rgba(${ACID}, 0)`);
      band.addColorStop(1, `rgba(${ACID}, ${(0.05 * k).toFixed(3)})`);
      ctx.fillStyle = band;
      ctx.fillRect(0, y - 140, w, 140);
      ctx.fillStyle = `rgba(${ACID}, ${(0.28 * k).toFixed(3)})`;
      ctx.fillRect(0, y, w, 1);
    }

    // the targets: small squares, lit acid green after the scan passes, steel otherwise
    const pointer = this.crosshair() ? this.pointer : null;
    let closest = -1;
    let closestD = LOCK_RADIUS;
    this.targets.forEach((p, i) => {
      const heat = Math.max(0, 1 - (this.time - this.lit[i]) / AFTERGLOW_MS);
      const s = 2 + Math.round(p.life * 2);
      const alpha = (0.18 + heat * 0.7) * k;
      ctx.fillStyle = heat > 0.02 ? `rgba(${ACID}, ${alpha.toFixed(3)})` : `rgba(${STEEL}, ${(0.18 * k).toFixed(3)})`;
      ctx.fillRect(Math.round(p.x) - s / 2, Math.round(p.y) - s / 2, s, s);
      if (pointer) {
        const d = Math.hypot(p.x - pointer.x, p.y - pointer.y);
        if (d < LOCK_RADIUS) {
          this.brackets(ctx, p.x, p.y, 9, `rgba(${STEEL}, ${(0.45 * (1 - d / LOCK_RADIUS) * k).toFixed(3)})`);
          if (d < closestD) {
            closestD = d;
            closest = i;
          }
        }
      }
    });

    if (pointer) {
      // the operator's crosshair
      ctx.fillStyle = `rgba(${STEEL}, ${(0.07 * k).toFixed(3)})`;
      ctx.fillRect(0, Math.round(pointer.y), w, 1);
      ctx.fillRect(Math.round(pointer.x), 0, 1, h);
      ctx.font = '11px "JetBrains Mono Variable", ui-monospace, monospace';
      ctx.fillStyle = `rgba(${STEEL}, ${(0.45 * k).toFixed(3)})`;
      const label = `X ${String(Math.round(pointer.x)).padStart(4, '0')}  Y ${String(Math.round(pointer.y)).padStart(4, '0')}`;
      ctx.fillText(label, pointer.x + 12, pointer.y - 10);
      if (closest >= 0) {
        const t = this.targets[closest];
        this.brackets(ctx, t.x, t.y, 14, `rgba(${ALERT}, ${(0.85 * k).toFixed(3)})`);
        ctx.strokeStyle = `rgba(${ALERT}, ${(0.35 * k).toFixed(3)})`;
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(pointer.x, pointer.y);
        ctx.lineTo(t.x, t.y);
        ctx.stroke();
      }
    }
  }

  /** Four corner brackets around a point: the "target lock" mark. */
  private brackets(ctx: CanvasRenderingContext2D, x: number, y: number, r: number, color: string): void {
    const l = Math.max(3, r * 0.45);
    ctx.strokeStyle = color;
    ctx.lineWidth = 1;
    ctx.beginPath();
    for (const [sx, sy] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) {
      const cx = x + sx * r;
      const cy = y + sy * r;
      ctx.moveTo(cx, cy - sy * l);
      ctx.lineTo(cx, cy);
      ctx.lineTo(cx - sx * l, cy);
    }
    ctx.stroke();
  }
}
