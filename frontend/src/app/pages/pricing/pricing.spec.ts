import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';

import { Pricing, goTo } from './pricing';
import { AuthService } from '../../core/auth/auth.service';
import { Me, PlanOffer } from '../../core/api/models';

const PLANS: PlanOffer[] = [
  { id: 'MONTHLY', label: 'Monthly', priceUsd: 15, period: 'month', limitedOffer: false, available: true },
  { id: 'QUARTERLY', label: '3 months', priceUsd: 30, period: '3 months', limitedOffer: false, available: true },
  { id: 'YEARLY', label: 'Yearly', priceUsd: 89.99, period: 'year', limitedOffer: true, available: true },
];
const ME: Me = {
  id: '1', email: 'me@example.com', pro: false, plan: null, subscriptionStatus: null,
  renewsAt: null, endsAt: null, freeTriesLeft: 1, manageUrl: null,
};

describe('Pricing', () => {
  let http: HttpTestingController;

  function render(me: Me | null) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).me.set(me);
    const fixture = TestBed.createComponent(Pricing);
    fixture.detectChanges();
    http.expectOne('/api/billing/plans').flush(PLANS);
    fixture.detectChanges();
    return fixture;
  }

  it('shows the three plans, their prices and the yearly limited offer', () => {
    const page = render(null).nativeElement as HTMLElement;
    const text = page.textContent ?? '';

    expect(page.querySelectorAll('.plan').length).toBe(3);
    expect(text).toContain('$15');
    expect(text).toContain('$30');
    expect(text).toContain('$89.99');
    expect(page.querySelector('[data-plan="YEARLY"] .offer')?.textContent).toContain('Limited offer');
    expect(page.querySelector('[data-plan="QUARTERLY"]')?.textContent).toContain('$10.00 a month · save 33%');
    expect(text).toContain('15 free tries');
  });

  it('asks a visitor to create an account before paying', () => {
    const fixture = render(null);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[data-plan="MONTHLY"] button')!.click();

    expect(navigate).toHaveBeenCalledWith(['/signup'], { queryParams: { next: '/pricing' } });
  });

  it('sends a logged-in account to the payment page of the plan', () => {
    const fixture = render(ME);
    const go = vi.spyOn(goTo, 'url').mockImplementation(() => undefined);

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[data-plan="YEARLY"] button')!.click();
    const request = http.expectOne('/api/billing/checkout');
    expect(request.request.body).toEqual({ plan: 'YEARLY' });
    request.flush({ url: 'https://pay.example/checkout/1' });

    expect(go).toHaveBeenCalledWith('https://pay.example/checkout/1');
  });

  it('says clearly when payments are not set up yet', () => {
    const fixture = render(ME);

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[data-plan="MONTHLY"] button')!.click();
    http.expectOne('/api/billing/checkout').flush(
      { detail: 'Payments are not set up yet on this HYPECLUTCH server.' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.error')?.textContent).toContain('not set up yet');
  });
});
