import { Component, DestroyRef, OnInit, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { Publication, PublishAccount, PublishPlatform, PublishPrivacy } from '../../core/api/models';
import { PublishApi } from '../../core/api/publish-api';
import { errorMessage } from '../../core/api/streams-api';
import { Icons } from '../../shared/ui/icons';

const POLL_MS = 2500;
export const PLATFORM_NAME: Record<PublishPlatform, string> = { YOUTUBE: 'YouTube Shorts', TIKTOK: 'TikTok' };

/** Sends the finished vertical video to YouTube Shorts or, as a draft, to TikTok. Only when the user clicks. */
@Component({
  selector: 'hc-publish-panel',
  imports: [RouterLink, LucideAngularModule],
  templateUrl: './publish-panel.html',
  styleUrl: './publish-panel.scss',
})
export class PublishPanel implements OnInit {
  readonly clipId = input.required<string>();
  /** The title written on the video: a good first title for the post too. */
  readonly hook = input<string | null>(null);

  private readonly api = inject(PublishApi);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly icons = Icons;
  protected readonly name = PLATFORM_NAME;

  private readonly accounts = signal<PublishAccount[]>([]);
  protected readonly connected = computed(() => this.accounts().filter((a) => a.connected));
  protected readonly canConnect = computed(() => this.accounts().some((a) => a.configured && !a.connected));
  protected readonly posts = signal<Publication[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly sending = signal(false);

  protected readonly title = linkedSignal(() => this.hook() ?? '');
  protected readonly description = signal('');
  protected readonly privacy = signal<PublishPrivacy>('PRIVATE');
  protected readonly privacies: { value: PublishPrivacy; label: string }[] = [
    { value: 'PRIVATE', label: 'Private: only you' },
    { value: 'UNLISTED', label: 'Unlisted: people with the link' },
    { value: 'PUBLIC', label: 'Public: everyone' },
  ];

  private poll: ReturnType<typeof setTimeout> | undefined;

  ngOnInit(): void {
    this.destroyRef.onDestroy(() => clearTimeout(this.poll));
    this.api.accounts().subscribe({ next: (a) => this.accounts.set(a), error: () => undefined });
    this.load();
  }

  protected underWay(platform: PublishPlatform): boolean {
    return this.posts().some((p) => p.platform === platform && (p.status === 'PENDING' || p.status === 'SENDING'));
  }

  protected publish(platform: PublishPlatform): void {
    if (!this.title().trim() || this.sending()) return;
    this.error.set(null);
    this.sending.set(true);
    this.api
      .publish(this.clipId(), { platform, title: this.title().trim(), description: this.description().trim(), privacy: this.privacy() })
      .subscribe({
        next: (post) => {
          this.sending.set(false);
          this.posts.update((posts) => [post, ...posts]);
          this.later();
        },
        error: (err: unknown) => {
          this.sending.set(false);
          this.error.set(errorMessage(err));
        },
      });
  }

  private load(): void {
    this.api.list(this.clipId()).subscribe({
      next: (posts) => {
        this.posts.set(posts);
        this.later();
      },
      error: () => undefined,
    });
  }

  /** Asks again until nothing is being sent anymore. */
  private later(): void {
    clearTimeout(this.poll);
    const busy = this.posts().some((p) => p.status === 'PENDING' || p.status === 'SENDING');
    if (busy && !this.destroyRef.destroyed) this.poll = setTimeout(() => this.load(), POLL_MS);
  }
}
