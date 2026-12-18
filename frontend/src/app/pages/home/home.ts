import { afterNextRender, Component, computed, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';

import { hypeLevel, HYPE_LEVEL_LABEL } from '../../core/hype/hype-level';
import { hypeScore, isHighlightWindow, MAX_RATIO } from '../../core/hype/hype-score';
import { HypeLine } from './hype-line';
import { HeroScene } from './hero-scene';
import { ParticleField } from '../../shared/fx/particle-field';
import { clock, findHighlights, SAMPLE_STREAM } from './sample-stream';

/** The channel's usual pace in the "try it" section: per 5-second window. */
const USUAL = { messages: 20, chatters: 8 } as const;
const TRY_START = { messages: 30, chatters: 10 } as const;
/** Same query as .track.held in home.scss: where the four-moments stage is pinned and scrolled through. */
const HELD_MEDIA = '(min-width: 900px) and (min-height: 760px)';

/** Public homepage: what HYPECUT does, shown on a sample stream, ending in "Open the dashboard". Calls no API. */
@Component({
  selector: 'hc-home',
  imports: [RouterLink, HypeLine, HeroScene, ParticleField],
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
