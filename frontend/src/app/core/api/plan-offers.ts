import { PlanOffer } from './models';

/**
 * The price list shown on the homepage, which works without the backend (it makes no request).
 * The /pricing page and the payment always use the server's list (GET /api/billing/plans): keep both in step.
 */
export const PLAN_OFFERS: PlanOffer[] = [
  { id: 'MONTHLY', label: 'Monthly', priceUsd: 15, period: 'month', limitedOffer: false, available: true },
  { id: 'QUARTERLY', label: '3 months', priceUsd: 30, period: '3 months', limitedOffer: false, available: true },
  { id: 'YEARLY', label: 'Yearly', priceUsd: 89.99, period: 'year', limitedOffer: true, available: true },
];
