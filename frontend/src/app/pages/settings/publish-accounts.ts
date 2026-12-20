import { Component, OnInit, inject, input, signal } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { PublishAccount } from '../../core/api/models';
import { PublishApi } from '../../core/api/publish-api';
import { errorMessage } from '../../core/api/streams-api';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { Icons } from '../../shared/ui/icons';

/** Connects the YouTube and TikTok accounts the vertical videos are posted to. */
@Component({
  selector: 'hc-publish-accounts',
  imports: [LucideAngularModule],
  templateUrl: './publish-accounts.html',
  styleUrl: './settings.scss',
})
export class PublishAccounts implements OnInit {
  readonly result = input<string>();
  readonly local = input(false);

  protected readonly api = inject(PublishApi);
  private readonly confirm = inject(ConfirmService);
  protected readonly icons = Icons;
  protected readonly accounts = signal<PublishAccount[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly text = {
    YOUTUBE: {
      name: 'YouTube Shorts',
      about: 'Posts a vertical clip on your channel when you press the button. HYPECLUTCH can add videos, nothing else.',
      keys: 'YOUTUBE_CLIENT_ID / YOUTUBE_CLIENT_SECRET',
    },
    TIKTOK: {
      name: 'TikTok',
      about: 'Sends a vertical clip to your TikTok app as a draft. You write the caption and post it there.',
      keys: 'TIKTOK_CLIENT_KEY / TIKTOK_CLIENT_SECRET',
    },
  };

  ngOnInit(): void {
    const result = this.result();
    if (result && result !== 'connected') this.error.set(result);
    this.load();
  }

  protected async disconnect(account: PublishAccount): Promise<void> {
    const name = this.text[account.platform].name;
    const ok = await this.confirm.ask({
      title: `Disconnect ${name}?`,
      message: 'HYPECLUTCH forgets this account. The videos already posted stay where they are.',
      confirmLabel: 'Disconnect',
      danger: true,
    });
    if (!ok) return;
    this.api.disconnect(account.platform).subscribe({
      next: () => this.load(),
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  private load(): void {
    this.api.accounts().subscribe({
      next: (accounts) => this.accounts.set(accounts),
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }
}
