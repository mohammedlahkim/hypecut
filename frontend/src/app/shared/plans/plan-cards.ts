import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import { PlanId, PlanOffer } from '../../core/api/models';

/** Monthly price of a plan, to compare them: $30 for 3 months = $10/month. */
export function perMonth(plan: Pick<PlanOffer, 'id' | 'priceUsd'>): number {
  const months = plan.id === 'YEARLY' ? 12 : plan.id === 'QUARTERLY' ? 3 : 1;
  return plan.priceUsd / months;
}

/** "Save 33%" next to a plan, against paying monthly. */
export function savingPercent(plan: Pick<PlanOffer, 'id' | 'priceUsd'>, monthly: number): number {
  return Math.round((1 - perMonth(plan) / monthly) * 100);
}

/** The three plans side by side. The page decides what "Choose" does (log in first, or go to the payment page). */
@Component({
  selector: 'hc-plan-cards',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let monthly = monthlyPrice();
    <ul class="plans">
      @for (plan of plans(); track plan.id) {
        <li class="plan" [class.featured]="plan.limitedOffer" [attr.data-plan]="plan.id">
          @if (plan.limitedOffer) {
            <span class="offer hud-label">Limited offer</span>
          }
          <h3>{{ plan.label }}</h3>
          <p class="price"><span class="amount">\${{ plan.priceUsd }}</span><span class="per">/ {{ plan.period }}</span></p>
          <p class="month">
            @if (plan.id === 'MONTHLY') {
              Billed every month
            } @else {
              \${{ perMonth(plan).toFixed(2) }} a month · save {{ savingPercent(plan, monthly) }}%
            }
          </p>
          <button class="btn" [class.btn-primary]="plan.limitedOffer" [class.btn-secondary]="!plan.limitedOffer"
                  [disabled]="busy() !== null" (click)="choose.emit(plan.id)">
            {{ busy() === plan.id ? 'Opening…' : cta() }}
          </button>
        </li>
      }
    </ul>
  `,
  styles: `
    .plans {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: 1rem;
      margin: 0;
      padding: 0;
      list-style: none;
      @media (max-width: 820px) { grid-template-columns: minmax(0, 1fr); }
    }
    .plan {
      position: relative;
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      padding: 1.5rem 1.25rem 1.25rem;
      border: 1px solid var(--hc-border);
      border-radius: var(--hc-radius-lg);
      background: rgba(21, 24, 22, 0.75);
    }
    .plan.featured { border-color: var(--hc-acid); }
    .offer {
      position: absolute;
      top: -0.7rem;
      left: 1.25rem;
      padding: 0.15rem 0.5rem;
      color: var(--hc-bg);
      background: var(--hc-acid);
      font-size: 0.7rem;
    }
    h3 { margin: 0; font-size: 1.1rem; }
    .price { margin: 0; display: flex; align-items: baseline; gap: 0.4rem; }
    .amount { font-family: var(--hc-font-display); font-size: 2.6rem; line-height: 1; color: var(--hc-text); }
    .per, .month { color: var(--hc-text-2); font-size: 0.85rem; }
    .month { margin: 0 0 0.75rem; flex: 1; }
  `,
})
export class PlanCards {
  readonly plans = input.required<PlanOffer[]>();
  readonly cta = input('Choose this plan');
  /** The plan whose payment page is opening, if any. */
  readonly busy = input<PlanId | null>(null);
  readonly choose = output<PlanId>();

  protected readonly perMonth = perMonth;
  protected readonly savingPercent = savingPercent;

  protected monthlyPrice(): number {
    return this.plans().find((plan) => plan.id === 'MONTHLY')?.priceUsd ?? 15;
  }
}
