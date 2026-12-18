import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/**
 * Text that a "hype wave" runs through once when it appears: each letter swells (heavier, wider)
 * then settles, from left to right, like a spike moving across a chat. Screen readers get the plain text.
 */
@Component({
  selector: 'hc-wave-text',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="sr-only">{{ text() }}</span>
    <span aria-hidden="true">
      @for (word of words(); track $index) {
        <span class="word">
          @for (letter of word.letters; track $index) {
            <span class="l" [style.--i]="word.start + $index">{{ letter }}</span>
          }
        </span>{{ ' ' }}
      }
    </span>
  `,
  styles: `
    .word { display: inline-block; white-space: nowrap; }
    .l {
      display: inline-block;
      animation: wave 900ms var(--hc-spring) both;
      animation-delay: calc(var(--i) * 28ms + 150ms);
    }
    @keyframes wave {
      0% { font-weight: 300; font-stretch: 75%; transform: translateY(0.12em); opacity: 0.3; }
      45% { font-weight: 800; font-stretch: 100%; transform: translateY(-0.08em); opacity: 1; color: var(--hc-purple); }
      100% { transform: none; }
    }
    @media (prefers-reduced-motion: reduce) {
      .l { animation: none; }
    }
  `,
})
export class WaveText {
  readonly text = input.required<string>();

  protected readonly words = computed(() => {
    let start = 0;
    return this.text()
      .split(' ')
      .map((word) => {
        const entry = { letters: [...word], start };
        start += word.length + 1;
        return entry;
      });
  });
}
