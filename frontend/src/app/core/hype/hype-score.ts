/**
 * The hype score, exactly as the backend computes it (backend: com.hypecut.hype.HypeDetector).
 * Used by the homepage's "try it" sliders, so the demo never promises a different formula than the real one.
 * If the backend constants change, change them here too.
 */
export const MAX_RATIO = 4; // 4x the usual activity = hype 100
export const HIGHLIGHT_SCORE = 50;
export const MIN_MESSAGES = 10;

export interface ChatWindow {
  messages: number;
  chatters: number;
}

/** Score 0-100 of one 5-second window compared to the channel's usual (its last 2 minutes). */
export function hypeScore(current: ChatWindow, usual: ChatWindow): number {
  const messageRatio = current.messages / Math.max(usual.messages, 1);
  const chatterRatio = current.chatters / Math.max(usual.chatters, 1);
  // Geometric mean: messages AND chatters must rise. One spammer alone barely moves it.
  const ratio = Math.sqrt(messageRatio * chatterRatio);
  const normalized = (ratio - 1) / (MAX_RATIO - 1);
  return Math.round(Math.min(Math.max(normalized, 0), 1) * 100);
}

/** True when a window is strong enough to become a highlight (the backend also applies a cooldown). */
export function isHighlightWindow(score: number, messages: number): boolean {
  return score >= HIGHLIGHT_SCORE && messages >= MIN_MESSAGES;
}
