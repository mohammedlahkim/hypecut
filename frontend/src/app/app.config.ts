import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding, withInMemoryScrolling, withViewTransitions } from '@angular/router';

import { routes } from './app.routes';
import { sessionExpiredInterceptor } from './core/auth/session-expired.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // withComponentInputBinding: the ":id" of /streams/:id arrives as the component's "id" input.
    // withViewTransitions: the browser cross-fades between pages (View Transitions API, ignored where unsupported).
    // withInMemoryScrolling: a new page opens at the top (Back restores the old position), #anchors scroll.
    provideRouter(
      routes,
      withComponentInputBinding(),
      withViewTransitions(),
      withInMemoryScrolling({ scrollPositionRestoration: 'enabled', anchorScrolling: 'enabled' }),
    ),
    // The session is a cookie; Angular sends the XSRF-TOKEN cookie back as X-XSRF-TOKEN on every change (CSRF).
    provideHttpClient(withFetch(), withInterceptors([sessionExpiredInterceptor])),
  ]
};
