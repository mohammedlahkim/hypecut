import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { safeNext } from '../../core/auth/auth.guard';
import { errorMessage } from '../../core/api/streams-api';

/** /login and /signup: the same small form, the route says which one. */
@Component({
  selector: 'hc-auth-page',
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './auth-page.html',
  styleUrl: './auth-page.scss',
})
export class AuthPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** From the route data. */
  readonly mode = input<'login' | 'signup'>('login');
  /** ?next=/app/wall: where to go after. */
  readonly next = input<string | undefined>();

  protected readonly signup = computed(() => this.mode() === 'signup');
  protected email = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    if (this.busy()) return;
    if (this.signup() && this.password.length < 8) {
      this.error.set('Your password needs at least 8 characters.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const call = this.signup() ? this.auth.signup(this.email, this.password) : this.auth.login(this.email, this.password);
    call.subscribe({
      next: () => void this.router.navigateByUrl(safeNext(this.next())),
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        this.busy.set(false);
      },
    });
  }
}
