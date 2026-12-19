import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { HttpClient } from '@angular/common/http';

import { AuthService } from './auth.service';
import { authGuard, safeNext } from './auth.guard';
import { sessionExpiredInterceptor } from './session-expired.interceptor';
import { Me } from '../api/models';

const ME: Me = {
  id: '1', email: 'me@example.com', pro: false, plan: null, subscriptionStatus: null,
  renewsAt: null, endsAt: null, freeTriesLeft: 3, manageUrl: null,
};

describe('accounts in the page', () => {
  let http: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([sessionExpiredInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  it('counts a 401 from /me as logged out, not as an error', async () => {
    const loaded = auth.ensureLoaded();
    http.expectOne('/api/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(await loaded).toBeNull();
    expect(auth.loggedIn()).toBe(false);
  });

  it('remembers the account after logging in, and forgets it after logging out', () => {
    auth.login('me@example.com', 'password!').subscribe();
    http.expectOne('/api/auth/login').flush(ME);
    expect(auth.me()?.email).toBe('me@example.com');

    auth.logout().subscribe();
    http.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    expect(auth.me()).toBeNull();
  });

  it('sends a logged-out visitor of the dashboard to the login page, with the way back', async () => {
    const result = TestBed.runInInjectionContext(() =>
      authGuard({} as never, { url: '/app/wall' } as never),
    ) as Promise<UrlTree | boolean>;
    http.expectOne('/api/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });

    const tree = (await result) as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(tree)).toBe('/login?next=%2Fapp%2Fwall');
  });

  it('lets a logged-in account in', async () => {
    const result = TestBed.runInInjectionContext(() => authGuard({} as never, { url: '/app' } as never)) as Promise<unknown>;
    http.expectOne('/api/auth/me').flush(ME);
    expect(await result).toBe(true);
  });

  it('goes back to the login page when the session ends while using the app', () => {
    auth.me.set(ME);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    TestBed.inject(HttpClient).get('/api/streams').subscribe({ error: () => undefined });
    http.expectOne('/api/streams').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.me()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], expect.objectContaining({ queryParams: expect.any(Object) }));
  });

  it('only follows same-site paths after login', () => {
    expect(safeNext('/app/streams')).toBe('/app/streams');
    expect(safeNext('https://evil.example')).toBe('/app');
    expect(safeNext('//evil.example')).toBe('/app');
    expect(safeNext(null)).toBe('/app');
  });
});
