import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

/** The dashboard needs an account: logged-out visitors go to the login page, then come back where they wanted. */
export const authGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const me = await auth.ensureLoaded();
  return me ? true : router.createUrlTree(['/login'], { queryParams: { next: state.url } });
};

/** The login and signup pages are useless once logged in: straight to the dashboard. */
export const guestGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const me = await auth.ensureLoaded();
  return me ? router.createUrlTree(['/app']) : true;
};

/** Only same-site paths are followed after login (never an address on another site). */
export function safeNext(next: string | null | undefined): string {
  return next && next.startsWith('/') && !next.startsWith('//') ? next : '/app';
}
