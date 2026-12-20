import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';

import { errorMessage } from '../../core/api/streams-api';
import { AuthService } from '../../core/auth/auth.service';

/** Deletes the account for good, after asking for the password again. */
@Component({
  selector: 'hc-delete-account',
  imports: [FormsModule],
  template: `
    <section class="card">
      <h3>Delete my account</h3>
      <p class="muted small">Your streams, moments, clips and connections are deleted at once. This cannot be undone.</p>
      @if (open()) {
        <form class="delete" (ngSubmit)="remove()">
          <label class="field">Your password, to confirm
            <input type="password" name="password" autocomplete="current-password" required [(ngModel)]="password" />
          </label>
          <button class="btn-danger" type="submit" [disabled]="busy() || !password">{{ busy() ? 'Deleting…' : 'Delete everything' }}</button>
          <button class="btn-ghost" type="button" (click)="open.set(false)">Keep my account</button>
        </form>
        @if (error(); as message) {
          <p class="error" role="alert">{{ message }}</p>
        }
      } @else {
        <button class="btn-secondary btn-sm" (click)="open.set(true)">Delete my account…</button>
      }
    </section>
  `,
  styles: `
    .delete { display: flex; flex-wrap: wrap; align-items: end; gap: 0.75rem; }
  `,
})
export class DeleteAccount {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly open = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected password = '';

  protected remove(): void {
    this.busy.set(true);
    this.error.set(null);
    this.auth.deleteAccount(this.password).subscribe({
      next: () => void this.router.navigateByUrl('/'),
      error: (err: unknown) => {
        this.busy.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }
}
