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

import { browserMotionEnv, shouldAnimate } from '../../core/fx/frame-gate';
import { seeded } from '../../core/fx/random';

type Vec3 = [number, number, number];
type Mode = 'still' | 'loading' | '3d';

/** The 12 corners of an icosahedron and its 30 edges (pairs of corners at the shortest distance). */
function icosahedron(): { points: Vec3[]; edges: [number, number][] } {
  const t = (1 + Math.sqrt(5)) / 2;
  const points: Vec3[] = [
    [-1, t, 0], [1, t, 0], [-1, -t, 0], [1, -t, 0],
    [0, -1, t], [0, 1, t], [0, -1, -t], [0, 1, -t],
    [t, 0, -1], [t, 0, 1], [-t, 0, -1], [-t, 0, 1],
  ];
  const edges: [number, number][] = [];
  for (let i = 0; i < points.length; i++) {
    for (let j = i + 1; j < points.length; j++) {
      const d = Math.hypot(points[i][0] - points[j][0], points[i][1] - points[j][1], points[i][2] - points[j][2]);
      if (Math.abs(d - 2) < 1e-6) edges.push([i, j]);
    }
  }
  return { points, edges };
}

/** Rotates around Y then X and projects to a 400x400 box: used for the still drawing. */
function project([x, y, z]: Vec3, ry: number, rx: number): { x: number; y: number; z: number } {
  const x1 = x * Math.cos(ry) + z * Math.sin(ry);
  const z1 = -x * Math.sin(ry) + z * Math.cos(ry);
  const y1 = y * Math.cos(rx) - z1 * Math.sin(rx);
  const z2 = y * Math.sin(rx) + z1 * Math.cos(rx);
  const s = 300 / (6 - z2);
  return { x: 200 + x1 * s * 1.25, y: 200 + y1 * s * 1.25, z: z2 };
}

/**
 * The homepage's opening object: a slowly turning wireframe icosahedron (the crowd's shape) inside a shell
 * of glowing particles. It tilts toward the pointer and turns faster as you scroll. Three.js is loaded only
 * here, lazily, and only when motion is allowed; otherwise a still SVG drawing of the same shape is shown.
 */
@Component({
  selector: 'hc-hero-scene',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true', '[class.ready]': "mode() === '3d'" },
  template: `
    <svg class="fallback" viewBox="0 0 400 400" focusable="false">
      <defs>
        <radialGradient id="hs-core" cx="50%" cy="50%" r="50%">
          <stop offset="0" stop-color="#9b5cff" stop-opacity="0.35" />
          <stop offset="1" stop-color="#9b5cff" stop-opacity="0" />
        </radialGradient>
      </defs>
      <circle cx="200" cy="200" r="190" fill="url(#hs-core)" />
      @for (e of drawing.edges; track $index) {
        <line [attr.x1]="e.x1" [attr.y1]="e.y1" [attr.x2]="e.x2" [attr.y2]="e.y2" [attr.stroke-opacity]="e.o" />
      }
      @for (d of drawing.dust; track $index) {
        <circle class="dust" [attr.cx]="d.x" [attr.cy]="d.y" [attr.r]="d.r" [attr.fill]="d.c" />
      }
    </svg>
    <div class="stage" #stage></div>
  `,
  styles: `
    :host {
      position: relative;
      display: block;
      aspect-ratio: 1;
      pointer-events: none;
    }
    .fallback,
    .stage {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
    }
    .fallback {
      transition: opacity 600ms var(--hc-ease);
      line {
        stroke: #b98cff;
        stroke-width: 1.2;
      }
    }
    :host(.ready) .fallback {
      opacity: 0;
    }
    .stage ::ng-deep canvas {
      display: block;
      width: 100% !important;
      height: 100% !important;
    }
  `,
})
export class HeroScene {
  /** true = still drawing only, false = 3D, null = decide from the browser (reduced motion). */
  readonly still = input<boolean | null>(null);
  readonly mode = signal<Mode>('still');

  protected readonly drawing = this.buildDrawing();
  private readonly stage = viewChild.required<ElementRef<HTMLDivElement>>('stage');

  constructor() {
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      const still = this.still();
      const animate = still === null ? !browserMotionEnv().reducedMotion : !still;
      if (!animate) return;
      this.mode.set('loading');
      void this.start(destroyRef);
    });
  }

  private buildDrawing() {
    const { points, edges } = icosahedron();
    const ry = 0.55;
    const rx = -0.35;
    const p = points.map((v) => project(v, ry, rx));
    const rand = seeded(11);
    const palette = ['#9b5cff', '#22e1ff', '#c6ff3d'];
    return {
      edges: edges.map(([a, b]) => ({
        x1: p[a].x.toFixed(1),
        y1: p[a].y.toFixed(1),
        x2: p[b].x.toFixed(1),
        y2: p[b].y.toFixed(1),
        // edges at the back are fainter, for depth
        o: (0.35 + ((p[a].z + p[b].z) / 2 + 1.9) * 0.17).toFixed(2),
      })),
      dust: Array.from({ length: 70 }, (_, i) => {
        const a = rand() * Math.PI * 2;
        const r = 150 + rand() * 45;
        return {
          x: (200 + Math.cos(a) * r).toFixed(1),
          y: (200 + Math.sin(a) * r * 0.92).toFixed(1),
          r: (0.6 + rand() * 1.4).toFixed(2),
          c: palette[i % 9 === 0 ? 2 : i % 3 === 0 ? 1 : 0],
        };
      }),
    };
  }

  private async start(destroyRef: DestroyRef): Promise<void> {
    let destroyed = false;
    destroyRef.onDestroy(() => (destroyed = true));

    const THREE = await import('three');
    if (destroyed) return;
    const host = this.stage().nativeElement;

    let renderer: import('three').WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'low-power' });
    } catch {
      this.mode.set('still'); // no WebGL: keep the still drawing
      return;
    }
    renderer.setPixelRatio(Math.min(devicePixelRatio || 1, 2));
    renderer.setClearColor(0x000000, 0);
    host.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(40, 1, 0.1, 50);
    camera.position.z = 6.2;

    const group = new THREE.Group();
    scene.add(group);

    // the crowd's shape: outer wireframe in violet, an inner counter-rotating core in cyan
    const outerGeo = new THREE.EdgesGeometry(new THREE.IcosahedronGeometry(1.55, 1));
    const outer = new THREE.LineSegments(
      outerGeo,
      new THREE.LineBasicMaterial({ color: 0xb98cff, transparent: true, opacity: 0.85 }),
    );
    const innerGeo = new THREE.EdgesGeometry(new THREE.OctahedronGeometry(0.72, 0));
    const inner = new THREE.LineSegments(
      innerGeo,
      new THREE.LineBasicMaterial({ color: 0x22e1ff, transparent: true, opacity: 0.9 }),
    );
    group.add(outer, inner);

    // the voices: a shell of glowing points, a few burning acid lime
    const small = innerWidth < 700;
    const count = small ? 700 : 1600;
    const rand = seeded(23);
    const positions = new Float32Array(count * 3);
    const colors = new Float32Array(count * 3);
    const violet = new THREE.Color(0x9b5cff);
    const cyan = new THREE.Color(0x22e1ff);
    const lime = new THREE.Color(0xc6ff3d);
    for (let i = 0; i < count; i++) {
      const u = rand() * 2 - 1;
      const a = rand() * Math.PI * 2;
      const r = 2.1 + Math.pow(rand(), 2) * 1.6;
      const s = Math.sqrt(1 - u * u);
      positions.set([Math.cos(a) * s * r, u * r * 0.9, Math.sin(a) * s * r], i * 3);
      const c = i % 23 === 0 ? lime : i % 4 === 0 ? cyan : violet;
      colors.set([c.r, c.g, c.b], i * 3);
    }
    const dustGeo = new THREE.BufferGeometry();
    dustGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    dustGeo.setAttribute('color', new THREE.BufferAttribute(colors, 3));
    const dustMat = new THREE.PointsMaterial({
      size: small ? 0.045 : 0.035,
      vertexColors: true,
      transparent: true,
      opacity: 0.9,
      blending: THREE.AdditiveBlending,
      depthWrite: false,
    });
    const dust = new THREE.Points(dustGeo, dustMat);
    scene.add(dust);

    const resize = () => {
      const w = host.clientWidth || 1;
      const h = host.clientHeight || 1;
      renderer.setSize(w, h, false);
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
    };
    resize();
    const ro = typeof ResizeObserver === 'function' ? new ResizeObserver(resize) : null;
    ro?.observe(host);

    // pointer tilts the object toward you; scroll spins it a little faster
    let tx = 0;
    let ty = 0;
    let spin = 0;
    const onMove = (e: PointerEvent) => {
      tx = (e.clientX / innerWidth - 0.5) * 0.6;
      ty = (e.clientY / innerHeight - 0.5) * 0.45;
    };
    const onScroll = () => (spin = Math.min(scrollY / innerHeight, 2));
    addEventListener('pointermove', onMove, { passive: true });
    addEventListener('scroll', onScroll, { passive: true });

    let frame = 0;
    let last = performance.now();
    const tick = (now: number) => {
      frame = requestAnimationFrame(tick);
      const dt = Math.min(now - last, 50) / 1000;
      last = now;
      outer.rotation.y += dt * (0.18 + spin * 0.35);
      outer.rotation.x += dt * 0.05;
      inner.rotation.y -= dt * (0.4 + spin * 0.5);
      inner.rotation.z += dt * 0.12;
      dust.rotation.y += dt * 0.03;
      group.rotation.x += (ty - group.rotation.x) * 0.05;
      group.rotation.y += (tx - group.rotation.y) * 0.05;
      dust.rotation.x += (ty * 0.5 - dust.rotation.x) * 0.03;
      renderer.render(scene, camera);
    };
    const play = () => {
      cancelAnimationFrame(frame);
      if (shouldAnimate(browserMotionEnv())) {
        last = performance.now();
        frame = requestAnimationFrame(tick);
      }
    };
    document.addEventListener('visibilitychange', play);
    play();
    renderer.render(scene, camera);
    this.mode.set('3d');

    destroyRef.onDestroy(() => {
      cancelAnimationFrame(frame);
      ro?.disconnect();
      removeEventListener('pointermove', onMove);
      removeEventListener('scroll', onScroll);
      document.removeEventListener('visibilitychange', play);
      outerGeo.dispose();
      innerGeo.dispose();
      dustGeo.dispose();
      dustMat.dispose();
      renderer.dispose();
      renderer.domElement.remove();
    });
  }
}
