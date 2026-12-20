import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { errorMessage } from '../../core/api/streams-api';

/** /forgot-password asks for a link by email; /reset-password (opened from it) chooses the new password. */
@Component({
  selector: 'hc-password-page',
  imports: [FormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './password-page.html',
  styleUrl: './auth-page.scss',
})
export class PasswordPage {
  private readonly auth = inject(AuthService);
  /** The link's secret sits after "#", so it is never sent to a server by itself. */
  private readonly code = inject(ActivatedRoute).snapshot.fragment ?? '';

  readonly step = input<'forgot' | 'reset'>('forgot');
  protected email = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly done = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    if (this.busy()) return;
    const reset = this.step() === 'reset';
    if (reset && this.password.length < 8) {
      this.error.set('Your password needs at least 8 characters.');
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    (reset ? this.auth.resetPassword(this.code, this.password) : this.auth.forgotPassword(this.email)).subscribe({
      next: () => {
        this.busy.set(false);
        this.done.set(true);
      },
      error: (err: unknown) => {
        this.busy.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }
}
