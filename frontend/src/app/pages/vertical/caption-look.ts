import { CaptionLine, CaptionLook, VerticalLayout } from '../../core/api/models';

/** Same colours as CaptionLook on the backend. "light": white cannot be read on it. */
export const COLORS: { value: CaptionLook['color']; label: string; hex: string; light: boolean }[] = [
  { value: 'GREEN', label: 'Green', hex: '#b4ff1f', light: true },
  { value: 'YELLOW', label: 'Yellow', hex: '#ffd60a', light: true },
  { value: 'RED', label: 'Red', hex: '#ff3b4e', light: false },
  { value: 'BLUE', label: 'Blue', hex: '#2f9bff', light: false },
  { value: 'VIOLET', label: 'Violet', hex: '#a259ff', light: false },
];

export const STYLES: { value: CaptionLook['style']; label: string; text: string }[] = [
  { value: 'POP', label: 'Pop', text: 'Capitals, the spoken word lights up' },
  { value: 'BOX', label: 'Box', text: 'The spoken word is on a coloured box' },
  { value: 'CLASSIC', label: 'Classic', text: 'White, nothing moves' },
];

export const POSITIONS: { value: CaptionLook['position']; label: string }[] = [
  { value: 'TOP', label: 'Top' },
  { value: 'MIDDLE', label: 'Middle' },
  { value: 'BOTTOM', label: 'Bottom' },
];

/** Not every white space: "quoi\u00a0?" is one word (CaptionLine on the backend). */
export function words(line: CaptionLine): string[] {
  return line.text.trim().split(/[ \t\r\n]+/);
}

/** The word being said: the measured times, or the time of the line shared between the words if their number changed. */
export function spokenWord(line: CaptionLine, time: number): number {
  const all = words(line);
  let starts = line.words;
  if (starts?.length !== all.length) {
    const letters = all.reduce((sum, word) => sum + word.length + 1, 0);
    let before = 0;
    starts = all.map((word) => {
      const start = line.start + ((line.end - line.start) * before) / letters;
      before += word.length + 1;
      return start;
    });
  }
  return Math.max(0, starts.filter((start) => start <= time).length - 1); // they are in order
}

/** Where the captions start, in % of the height; null = placed from the bottom. Same as AssWriter on the backend. */
export function captionTop(look: CaptionLook, hook: string, mode: VerticalLayout['mode']): number | null {
  const camera = mode === 'FACECAM';
  if (look.position === 'BOTTOM') return null;
  if (look.position === 'MIDDLE') return ((camera ? 1130 : 890) / 1920) * 100;
  const hookLines = Math.ceil(hook.trim().length / 20);
  return (((camera ? 590 : 230) + (hookLines ? hookLines * 80 + 60 : 0)) / 1920) * 100;
}
