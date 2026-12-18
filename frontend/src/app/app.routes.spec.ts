import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { routes } from './app.routes';

describe('app routes', () => {
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter(routes)] });
    router = TestBed.inject(Router);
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

  it('sends unknown addresses to the homepage', async () => {
    expect(await land('/nope')).toBe('/');
  });
});
