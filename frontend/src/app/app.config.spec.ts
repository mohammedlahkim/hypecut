import { ViewportScroller } from '@angular/common';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';

import { App } from './app';
import { appConfig } from './app.config';
import { AuthService } from './core/auth/auth.service';

describe('appConfig router', () => {
  it('opens each new page at the top (the homepage is long: no landing halfway down the dashboard)', async () => {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const scrollTo = vi.spyOn(TestBed.inject(ViewportScroller), 'scrollToPosition');
    const router = TestBed.inject(Router);
    TestBed.inject(AuthService).me.set({
      id: '1', email: 'me@example.com', pro: false, plan: null, subscriptionStatus: null,
      renewsAt: null, endsAt: null, freeTriesLeft: 3, manageUrl: null,
    });

    // Boot the real root like main.ts does: the router starts its scroll handling in its bootstrap listener.
    const host = document.createElement('app-root');
    document.body.appendChild(host);
    const appRef = TestBed.inject(ApplicationRef);
    const root = appRef.bootstrap(App, host);

    await router.navigateByUrl('/');
    await router.navigateByUrl('/app/design-system');
    await new Promise((resolve) => setTimeout(resolve, 20)); // the router scrolls one tick after the navigation ends

    expect(scrollTo).toHaveBeenCalledWith([0, 0]);
    root.destroy();
    host.remove();
  });
});
