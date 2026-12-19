import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { PlanId, PlanOffer } from './models';

@Injectable({ providedIn: 'root' })
export class BillingApi {
  private readonly http = inject(HttpClient);

  plans(): Observable<PlanOffer[]> {
    return this.http.get<PlanOffer[]>('/api/billing/plans');
  }

  /** The URL of the payment page for this plan (the browser goes there, then comes back to Settings). */
  checkout(plan: PlanId): Observable<string> {
    return this.http.post<{ url: string }>('/api/billing/checkout', { plan }).pipe(map((response) => response.url));
  }
}
