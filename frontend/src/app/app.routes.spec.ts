import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { AuthService } from './core/auth/auth.service';

import { routes } from './app.routes';

describe('app routes', () => {
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
    router = TestBed.inject(Router);
    TestBed.inject(AuthService).me.set({
      id: '1', email: 'me@example.com', pro: false, plan: null, subscriptionStatus: null,
      renewsAt: null, endsAt: null, freeTriesLeft: 3, manageUrl: null,
    });
  });

  async function land(url: string): Promise<string> {
    await router.navigateByUrl(url);
    return router.url;
  }

  it('serves the homepage at /', async () => {
    expect(await land('/')).toBe('/');
  });

  it('serves the dashboard under /app', async () => {
    expect(await land('/app')).toBe('/app');
    expect(await land('/app/clips')).toBe('/app/clips');
  });

  it('sends old dashboard links to their /app address', async () => {
    expect(await land('/streams')).toBe('/app/streams');
    expect(await land('/streams/42')).toBe('/app/streams/42');
    expect(await land('/clips')).toBe('/app/clips');
    expect(await land('/settings')).toBe('/app/settings');
  });

  it('sends a logged-out visitor of the dashboard to the login page', async () => {
    TestBed.inject(AuthService).me.set(null);
    expect(await land('/app/wall')).toBe('/login?next=%2Fapp%2Fwall');
    expect(await land('/pricing')).toBe('/pricing');
  });

  it('serves the login, signup and pricing pages', async () => {
    TestBed.inject(AuthService).me.set(null);
    expect(await land('/login')).toBe('/login');
    expect(await land('/signup')).toBe('/signup');
  });

  it('sends unknown addresses to the homepage', async () => {
    expect(await land('/nope')).toBe('/');
  });
});
