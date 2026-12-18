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

type Mode = 'still' | 'loading' | '3d';

/** Play triangle pointing right, centred on its visual middle (shifted right a little, like a real play icon). */
const PLAY: [number, number][] = [
  [-0.62, 0.78],
  [-0.62, -0.78],
  [0.86, 0],
];

/**
 * The homepage's opening object: a play button made of light. A glowing ring with a solid-edged play triangle
 * inside, floating in a cloud of particles (the chat). It sways toward the pointer and swings wider as you scroll,
 * but never turns far enough to stop reading as "play". Three.js is loaded only here, lazily, and only when
 * motion is allowed; otherwise a still SVG drawing of the same play button is shown.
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
        <linearGradient id="hs-play" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stop-color="#b98cff" />
          <stop offset="0.6" stop-color="#22e1ff" />
          <stop offset="1" stop-color="#c6ff3d" />
        </linearGradient>
      </defs>
      <circle cx="200" cy="200" r="190" fill="url(#hs-core)" />
      <circle class="ring" cx="200" cy="200" r="118" />
      <circle class="ring thin" cx="200" cy="200" r="134" stroke-dasharray="3 9" />
      <polygon class="play" [attr.points]="drawing.play" />
      @for (d of drawing.dust; track $index) {
        <circle [attr.cx]="d.x" [attr.cy]="d.y" [attr.r]="d.r" [attr.fill]="d.c" />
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
      .ring {
        fill: none;
        stroke: #b98cff;
        stroke-width: 2;
        filter: drop-shadow(0 0 6px rgba(155, 92, 255, 0.9));
      }
      .ring.thin {
        stroke: #22e1ff;
        stroke-width: 1;
        stroke-opacity: 0.7;
      }
      .play {
        fill: rgba(155, 92, 255, 0.22);
        stroke: url(#hs-play);
        stroke-width: 2.5;
        stroke-linejoin: round;
        filter: drop-shadow(0 0 10px rgba(34, 225, 255, 0.6));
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
      this.start(destroyRef).catch(() => this.mode.set('still')); // offline / stale chunk: keep the still drawing
    });
  }

  private buildDrawing() {
    const rand = seeded(11);
    const palette = ['#9b5cff', '#22e1ff', '#c6ff3d'];
    return {
      play: PLAY.map(([x, y]) => `${(200 + x * 82).toFixed(1)},${(200 - y * 82).toFixed(1)}`).join(' '),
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

    const button = new THREE.Group();
    scene.add(button);
    const disposables: { dispose(): void }[] = [];
    const keep = <T extends { dispose(): void }>(x: T): T => (disposables.push(x), x);

    // the ring: a solid glowing circle, a thin dashed cyan orbit, and a faint halo tube
    const ringGeo = keep(new THREE.TorusGeometry(1.5, 0.035, 12, 128));
    const ring = new THREE.Mesh(ringGeo, keep(new THREE.MeshBasicMaterial({ color: 0xb98cff })));
    const haloGeo = keep(new THREE.TorusGeometry(1.5, 0.14, 12, 128));
    const halo = new THREE.Mesh(
      haloGeo,
      keep(new THREE.MeshBasicMaterial({ color: 0x7436ff, transparent: true, opacity: 0.18, blending: THREE.AdditiveBlending, depthWrite: false })),
    );
    const orbitPoints = Array.from({ length: 129 }, (_, i) => {
      const a = (i / 128) * Math.PI * 2;
      return new THREE.Vector3(Math.cos(a) * 1.72, Math.sin(a) * 1.72, 0);
    });
    const orbitGeo = keep(new THREE.BufferGeometry().setFromPoints(orbitPoints));
    const orbit = new THREE.Line(
      orbitGeo,
      keep(new THREE.LineDashedMaterial({ color: 0x22e1ff, dashSize: 0.05, gapSize: 0.12, transparent: true, opacity: 0.75 })),
    );
    orbit.computeLineDistances();

    // the play triangle: a thick extruded shape, translucent violet faces with bright cyan edges
    const shape = new THREE.Shape();
    shape.moveTo(PLAY[0][0], PLAY[0][1]);
    shape.lineTo(PLAY[1][0], PLAY[1][1]);
    shape.lineTo(PLAY[2][0], PLAY[2][1]);
    shape.closePath();
    const playGeo = keep(
      new THREE.ExtrudeGeometry(shape, { depth: 0.32, bevelEnabled: true, bevelThickness: 0.06, bevelSize: 0.06, bevelSegments: 2 }),
    );
    playGeo.translate(0, 0, -0.19);
    const playFill = new THREE.Mesh(
      playGeo,
      keep(new THREE.MeshBasicMaterial({ color: 0x9b5cff, transparent: true, opacity: 0.32, blending: THREE.AdditiveBlending, depthWrite: false })),
    );
    const playEdgeGeo = keep(new THREE.EdgesGeometry(playGeo, 20));
    const playEdges = new THREE.LineSegments(playEdgeGeo, keep(new THREE.LineBasicMaterial({ color: 0x22e1ff })));
    const play = new THREE.Group();
    play.add(playFill, playEdges);
    button.add(halo, ring, orbit, play);

    // the voices: a cloud of glowing points around the button, a few burning acid lime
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
    const dustGeo = keep(new THREE.BufferGeometry());
    dustGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    dustGeo.setAttribute('color', new THREE.BufferAttribute(colors, 3));
    const dust = new THREE.Points(
      dustGeo,
      keep(
        new THREE.PointsMaterial({
          size: small ? 0.045 : 0.035,
          vertexColors: true,
          transparent: true,
          opacity: 0.9,
          blending: THREE.AdditiveBlending,
          depthWrite: false,
        }),
      ),
    );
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

    // pointer tilts the button toward you; scroll makes it sway wider (never far enough to lose the play shape)
    let tx = 0;
    let ty = 0;
    let swing = 0;
    const onMove = (e: PointerEvent) => {
      tx = (e.clientX / innerWidth - 0.5) * 0.7;
      ty = (e.clientY / innerHeight - 0.5) * 0.5;
    };
    const onScroll = () => (swing = Math.min(scrollY / innerHeight, 1.5));
    addEventListener('pointermove', onMove, { passive: true });
    addEventListener('scroll', onScroll, { passive: true });

    let frame = 0;
    let t = 0;
    let last = performance.now();
    const tick = (now: number) => {
      frame = requestAnimationFrame(tick);
      const dt = Math.min(now - last, 50) / 1000;
      last = now;
      t += dt;
      // gentle sway plus pointer tilt, eased
      const sway = Math.sin(t * 0.6) * (0.28 + swing * 0.25);
      button.rotation.y += (tx + sway - button.rotation.y) * 0.05;
      button.rotation.x += (ty + Math.sin(t * 0.45) * 0.08 - button.rotation.x) * 0.05;
      orbit.rotation.z -= dt * 0.35;
      // the triangle breathes on the chat's 5-second beat
      const beat = 1 + Math.max(0, Math.cos((t * Math.PI * 2) / 5)) * 0.05;
      play.scale.setScalar(beat);
      play.position.z = 0.12 + Math.sin(t * 1.2) * 0.05;
      dust.rotation.y += dt * 0.03;
      dust.rotation.x += (ty * 0.5 - dust.rotation.x) * 0.03;
      renderer.render(scene, camera);
    };
    const playLoop = () => {
      cancelAnimationFrame(frame);
      if (shouldAnimate(browserMotionEnv())) {
        last = performance.now();
        frame = requestAnimationFrame(tick);
      }
    };
    document.addEventListener('visibilitychange', playLoop);
    playLoop();
    renderer.render(scene, camera);
    this.mode.set('3d');

    destroyRef.onDestroy(() => {
      cancelAnimationFrame(frame);
      ro?.disconnect();
      removeEventListener('pointermove', onMove);
      removeEventListener('scroll', onScroll);
      document.removeEventListener('visibilitychange', playLoop);
      disposables.forEach((d) => d.dispose());
      renderer.dispose();
      renderer.forceContextLoss();
      renderer.domElement.remove();
    });
  }
}
