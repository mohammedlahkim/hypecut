import { Component, OnInit, inject, input, signal } from '@angular/core';

import { IntegrationsApi } from '../../core/api/integrations-api';
import { Integrations } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';

/**
 * What is set up on this machine, and the Twitch account connection.
 * Secrets are never shown or typed here: they live in the .env file of the project.
 */
@Component({
  selector: 'app-settings',
  templateUrl: './settings.html',
  styleUrl: './settings.scss',
})
export class Settings implements OnInit {
  /** Query params set by the backend after the Twitch login: ?twitch=connected or ?twitch=error&reason=... */
  readonly twitch = input<string>();
  readonly reason = input<string>();

  private readonly api = inject(IntegrationsApi);

  protected readonly integrations = signal<Integrations | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly loginUrl = this.api.twitchLoginUrl;

  ngOnInit(): void {
    if (this.twitch() === 'error') {
      this.error.set(`Twitch connection failed: ${this.reason() ?? 'unknown reason'}`);
    }
    this.load();
  }

  protected setAutoClip(enabled: boolean): void {
    this.busy.set(true);
    this.api.setTwitchAutoClip(enabled).subscribe({
      next: () => this.load(),
      error: (err: unknown) => this.fail(err),
    });
  }

  protected disconnect(): void {
    if (!confirm('Disconnect your Twitch account from HYPECUT?')) {
      return;
    }
    this.busy.set(true);
    this.api.disconnectTwitch().subscribe({
      next: () => this.load(),
      error: (err: unknown) => this.fail(err),
    });
  }

  private load(): void {
    this.api.get().subscribe({
      next: (integrations) => {
        this.integrations.set(integrations);
        this.busy.set(false);
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  private fail(err: unknown): void {
    this.busy.set(false);
    this.error.set(errorMessage(err));
  }
}
