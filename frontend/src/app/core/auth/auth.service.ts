import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, firstValueFrom, map, of, tap } from 'rxjs';

import { Me } from '../api/models';

/**
 * The logged-in account. The session itself is an HttpOnly cookie the page cannot read:
 * this service only remembers what GET /api/auth/me answered.
 * undefined = not asked yet, null = logged out.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  readonly me = signal<Me | null | undefined>(undefined);
  readonly loggedIn = computed(() => !!this.me());

  /** Asks the server once (then reuses the answer). Never fails: a problem counts as logged out. */
  ensureLoaded(): Promise<Me | null> {
    const known = this.me();
    return known !== undefined ? Promise.resolve(known) : firstValueFrom(this.refresh());
  }

  refresh(): Observable<Me | null> {
    return this.http.get<Me>('/api/auth/me').pipe(
      catchError((error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 401) return of(null);
        throw error;
      }),
      catchError(() => of(null)),
      tap((me) => this.me.set(me)),
    );
  }

  signup(email: string, password: string): Observable<Me> {
    return this.http.post<Me>('/api/auth/signup', { email, password }).pipe(tap((me) => this.me.set(me)));
  }

  login(email: string, password: string): Observable<Me> {
    return this.http.post<Me>('/api/auth/login', { email, password }).pipe(tap((me) => this.me.set(me)));
  }

  /** Always succeeds for a valid email, whether an account uses it or not. */
  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/forgot-password', { email });
  }

  resetPassword(code: string, password: string): Observable<void> {
    return this.http.post<void>('/api/auth/reset-password', { code, password }).pipe(tap(() => this.me.set(null)));
  }

  /** The account and everything in it. Cannot be undone. */
  deleteAccount(password: string): Observable<void> {
    return this.http.post<void>('/api/auth/delete-account', { password }).pipe(tap(() => this.me.set(null)));
  }

  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null).pipe(
      catchError(() => of(undefined)),
      map(() => undefined),
      tap(() => this.me.set(null)),
    );
  }

  /** The session ended on the server (expired, logged out elsewhere). */
  forget(): void {
    this.me.set(null);
  }
}
