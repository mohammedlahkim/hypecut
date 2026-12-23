import { afterNextRender, Component, computed, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';

import { PLAN_OFFERS } from '../../core/api/plan-offers';
import { PlanCards } from '../../shared/plans/plan-cards';
import { Router, RouterLink } from '@angular/router';

import { hypeLevel, HYPE_LEVEL_LABEL } from '../../core/hype/hype-level';
import { hypeScore, isHighlightWindow, MAX_RATIO } from '../../core/hype/hype-score';
import { HypeLine } from './hype-line';
import { HomeExplainer } from './showcase/explainer';
import { HomeFeatures } from './showcase/features';
import { HomeHypeZone } from './showcase/hype-zone';
import { HomeMoments } from './showcase/moments';
import { HomeVertical } from './showcase/vertical';
import { HomeYourCall } from './showcase/your-call';
import { ScanField } from '../../shared/fx/scan-field';
import { clock, findHighlights, SAMPLE_STREAM } from './sample-stream';

/** The channel's usual pace in the "try it" section: per 5-second window. */
const USUAL = { messages: 20, chatters: 8 } as const;
const TRY_START = { messages: 30, chatters: 10 } as const;
/** Same query as .track.held in home.scss: where the four-moments stage is pinned and scrolled through. */
const HELD_MEDIA = '(min-width: 900px) and (min-height: 760px)';

/** Public homepage: what HYPECLUTCH does, shown on a sample stream, ending in "Open the dashboard". Calls no API. */
@Component({
  selector: 'hc-home',
  imports: [RouterLink, HypeLine, ScanField, PlanCards, HomeExplainer, HomeFeatures, HomeMoments, HomeYourCall, HomeVertical, HomeHypeZone],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly track = viewChild<ElementRef<HTMLElement>>('track');

  protected readonly still =
    typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---------- the sample stream ---------- */
  protected readonly highlights = findHighlights(SAMPLE_STREAM).map((h) => ({
    ...h,
    time: clock(h.seconds),
    pace: (1 + ((MAX_RATIO - 1) * h.score) / 100).toFixed(1),
  }));
  /** The one moment that comes close (42) but stays under the line. */
  protected readonly nearMiss = (() => {
    const window = SAMPLE_STREAM.filter((p) => p.seconds > 85 * 60 && p.seconds < 100 * 60);
    const top = window.reduce((best, p) => (p.score > best.score ? p : best));
    return { time: clock(top.seconds), score: top.score };
  })();

  /** Close-up of the biggest moment: 13 windows (65 s) around its peak. */
  protected readonly closeUp = (() => {
    const peak = this.highlights.reduce((best, h) => (h.score > best.score ? h : best));
    const index = SAMPLE_STREAM.findIndex((p) => p.seconds === peak.seconds);
    return SAMPLE_STREAM.slice(index - 6, index + 7).map((p) => ({
      ...p,
      time: clock(p.seconds),
      above: p.score >= 50,
      peak: p.seconds === peak.seconds,
    }));
  })();

  /** 0-1 while the held "four moments" stage scrolls by; null = no scroll tracking (reduced motion). */
  protected readonly progress = signal<number | null>(this.still ? null : 0);
  protected readonly activeHighlight = computed(() => {
    const p = this.progress();
    if (p === null) return -1;
    let active = -1;
    this.highlights.forEach((h, i) => {
      if (h.seconds / SAMPLE_STREAM[SAMPLE_STREAM.length - 1].seconds <= p) active = i;
    });
    return active;
  });

  /* ---------- try it ---------- */
  /** The sample multi-stream wall: made-up channels, scores and 3-minute lines (labelled as a sample). */
  /** The price list. Static: the homepage works without the backend. */
  protected readonly plans = PLAN_OFFERS;
  private readonly router = inject(Router);

  protected openPricing(): void {
    void this.router.navigate(['/pricing']);
  }

  /** The recorder's memory, drawn: 36 bars of 2 s. The clip keeps 25 s before the peak and 5 s after it. */
  protected readonly tape = Array.from({ length: 36 }, (_, i) => {
    const calm = 16 + 7 * Math.sin(i * 1.3) + 5 * Math.sin(i * 2.9);
    const burst = 78 * Math.exp(-(((i - 30) / 2.4) ** 2));
    return { height: Math.min(91, calm + burst), kept: i >= 18 && i < 33, peak: i === 30 };
  });

  protected readonly wallSample = [
    { name: 'nightshift', platform: 'Twitch', brand: 'var(--hc-twitch)', score: 18, level: 'Calm', color: '#9aa39a', seed: 1, base: 16, swing: 8 },
    { name: 'redzone', platform: 'Kick', brand: 'var(--hc-kick)', score: 86, level: 'Viral', color: '#ff3d33', seed: 2, base: 30, swing: 14, peak: true },
    { name: 'lowping', platform: 'YouTube', brand: 'var(--hc-youtube)', score: 34, level: 'Rising', color: '#b4ff1f', seed: 3, base: 26, swing: 10 },
    { name: 'arena_ops', platform: 'Twitch', brand: 'var(--hc-twitch)', score: 57, level: 'Hype', color: '#ff7a1a', seed: 4, base: 36, swing: 16 },
  ].map((t) => ({
    ...t,
    hit: t.peak === true,
    points: Array.from({ length: 24 }, (_, i) => {
      const wave = Math.sin(i * 0.7 + t.seed * 1.9) * t.swing * 0.5 + Math.sin(i * 1.9 + t.seed) * t.swing * 0.3;
      const climb = i > 17 ? ((i - 17) / 6) * (t.score - t.base) : 0; // the end of the line meets the score
      const score = Math.max(2, Math.min(98, t.base + wave + climb));
      return `${((i * 100) / 23).toFixed(1)},${(40 - score * 0.4).toFixed(1)}`;
    }).join(' '),
  }));

  protected readonly usual = USUAL;
  protected readonly messages = signal<number>(TRY_START.messages);
  protected readonly chatters = signal<number>(TRY_START.chatters);
  protected readonly score = computed(() =>
    hypeScore({ messages: this.messages(), chatters: this.chatters() }, USUAL),
  );
  protected readonly level = computed(() => hypeLevel(this.score()));
  protected readonly levelLabel = computed(() => HYPE_LEVEL_LABEL[this.level()]);
  protected readonly highlight = computed(() => isHighlightWindow(this.score(), this.messages()));

  protected setMessages(event: Event): void {
    this.messages.set(Number((event.target as HTMLInputElement).value));
  }

  protected setChatters(event: Event): void {
    this.chatters.set(Number((event.target as HTMLInputElement).value));
  }

  protected resetTry(): void {
    this.messages.set(TRY_START.messages);
    this.chatters.set(TRY_START.chatters);
  }

  protected readonly year = new Date().getFullYear();

  constructor() {
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      if (this.still) return;
      let frame = 0;
      const update = () => {
        frame = 0;
        const el = this.track()?.nativeElement;
        if (!el) return;
        const rect = el.getBoundingClientRect();
        const travel = rect.height - window.innerHeight;
        if (typeof matchMedia !== 'function' || !matchMedia(HELD_MEDIA).matches || travel <= 0) {
          this.progress.set(null); // stage not held (phones, short screens): show it complete
          return;
        }
        this.progress.set(Math.min(Math.max(-rect.top / travel, 0), 1));
      };
      const onScroll = () => {
        if (!frame) frame = requestAnimationFrame(update);
      };
      update();
      window.addEventListener('scroll', onScroll, { passive: true });
      window.addEventListener('resize', onScroll, { passive: true });
      destroyRef.onDestroy(() => {
        window.removeEventListener('scroll', onScroll);
        window.removeEventListener('resize', onScroll);
        cancelAnimationFrame(frame);
      });
    });
  }
}
