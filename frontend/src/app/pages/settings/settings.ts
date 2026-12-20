import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { Me } from '../../core/api/models';
import { toSignal } from '@angular/core/rxjs-interop';
import { LucideAngularModule } from 'lucide-angular';

import { IntegrationsApi } from '../../core/api/integrations-api';
import { Integrations } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { BackendHealth } from '../../core/health/backend-health';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { ToastService } from '../../shared/feedback/toast.service';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';
import { DeleteAccount } from './delete-account';
import { PublishAccounts } from './publish-accounts';

/**
 * What is set up on this machine, and the Twitch account connection.
 * Secrets are never shown or typed here: they live in the .env file of the project.
 */
@Component({
  selector: 'app-settings',
  imports: [RouterLink, LucideAngularModule, PlatformBadge, PublishAccounts, DeleteAccount],
  templateUrl: './settings.html',
  styleUrl: './settings.scss',
})
export class Settings implements OnInit {
  /** Query params set by the backend after the Twitch login: ?twitch=connected or ?twitch=error&reason=... */
  readonly twitch = input<string>();
  readonly reason = input<string>();
  /** ?billing=success: the payment page sent the user back here after paying. */
  readonly billing = input<string>();
  /** ?publish=connected, or the reason why YouTube / TikTok could not be connected. */
  readonly publish = input<string>();

  protected readonly auth = inject(AuthService);
  protected readonly paidBanner = signal(false);

  private readonly api = inject(IntegrationsApi);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly integrations = signal<Integrations | null>(null);
  /** On the user's own computer, explain how to set things up; on a server they cannot. */
  protected readonly local = computed(() => this.integrations()?.localVideos ?? false);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly loginUrl = this.api.twitchLoginUrl;
  protected readonly icons = Icons;
  protected readonly connectedBanner = signal(false);
  protected readonly backend = toSignal(inject(BackendHealth).status());

  /** How many of the 5 features are usable right now. */
  protected readonly readyCount = computed(() => {
    const i = this.integrations();
    return i ? [i.twitchChat, i.kickChat, i.youtubeChat, i.ffmpeg, i.twitchClips.connected].filter(Boolean).length : 0;
  });
  protected readonly readyTotal = 5;

  ngOnInit(): void {
    this.connectedBanner.set(this.twitch() === 'connected');
    if (this.twitch() === 'error') {
      this.error.set(`Twitch connection failed: ${this.reason() ?? 'unknown reason'}`);
    }
    this.load();
    if (this.billing() === 'success') {
      // The payment provider tells the server a few seconds after the payment: ask again a bit later.
      this.paidBanner.set(true);
      this.auth.refresh().subscribe();
      const later = setTimeout(() => this.auth.refresh().subscribe(), 5000);
      this.destroyRef.onDestroy(() => clearTimeout(later));
    }
  }

  /** "Renews on 18 Jan 2027" / "Ends on ..." for the plan card. */
  protected planDate(me: Me): string | null {
    const date = me.endsAt && me.subscriptionStatus === 'cancelled' ? me.endsAt : me.renewsAt;
    if (!date) return null;
    const day = new Date(date).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
    return me.subscriptionStatus === 'cancelled' ? `Ends on ${day}` : `Renews on ${day}`;
  }

  protected planName(me: Me): string {
    return { MONTHLY: 'Monthly', QUARTERLY: '3 months', YEARLY: 'Yearly' }[me.plan ?? 'MONTHLY'];
  }

  protected setAutoClip(enabled: boolean): void {
    this.busy.set(true);
    this.api.setTwitchAutoClip(enabled).subscribe({
      next: () => {
        this.toast.success(enabled ? 'Automatic Twitch clips on.' : 'Automatic Twitch clips off.');
        this.load();
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  protected async disconnect(): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'Disconnect Twitch?',
      message: 'HYPECLUTCH forgets your Twitch account and stops creating Twitch clips. You can connect again at any time.',
      confirmLabel: 'Disconnect',
      danger: true,
    });
    if (!ok) {
      return;
    }
    this.busy.set(true);
    this.api.disconnectTwitch().subscribe({
      next: () => {
        this.toast.info('Twitch account disconnected.');
        this.load();
      },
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
