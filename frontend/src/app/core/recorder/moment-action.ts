import { MomentAction } from '../api/models';

/** Same rule as MomentAction on the backend: "big" is what the dashboard shows as viral. */
export const BIG_SCORE = 75;

export function clipsMoment(action: MomentAction, score: number): boolean {
  return action === 'VIDEO' || action === 'SAVE' || (action === 'BIG' && score >= BIG_SCORE);
}
