import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { BillingApi } from '../../core/api/billing-api';
import { PlanId, PlanOffer } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { AuthService } from '../../core/auth/auth.service';
import { PlanCards } from '../../shared/plans/plan-cards';

/** Where the browser goes to pay. A function so tests can replace it. */
export const goTo = { url: (url: string) => window.location.assign(url) };

/** /pricing: the 15 free tries, the 3 plans, and the way to buy one. */
@Component({
  selector: 'hc-pricing',
  imports: [RouterLink, PlanCards],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './pricing.html',
  styleUrl: './pricing.scss',
})
export class Pricing implements OnInit {
  private readonly billing = inject(BillingApi);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);

  /** ?reason=tries when the dashboard sent the user here because the free tries are used. */
  readonly reason = input<string | undefined>();

  protected readonly plans = signal<PlanOffer[] | null>(null);
  protected readonly busy = signal<PlanId | null>(null);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    void this.auth.ensureLoaded();
    this.billing.plans().subscribe({
      next: (plans) => this.plans.set(plans),
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  protected choose(plan: PlanId): void {
    const me = this.auth.me();
    if (!me) {
      void this.router.navigate(['/signup'], { queryParams: { next: '/pricing' } });
      return;
    }
    if (me.pro) {
      void this.router.navigate(['/app/settings']);
      return;
    }
    this.busy.set(plan);
    this.error.set(null);
    this.billing.checkout(plan).subscribe({
      next: (url) => goTo.url(url),
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        this.busy.set(null);
      },
    });
  }
}
