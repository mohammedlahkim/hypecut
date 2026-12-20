import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { ClipsApi } from '../../core/api/clips-api';
import { Clip, VideoFile } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { ServerFeatures } from '../../core/server-features';
import { formatTime, parseTime, timeAgo } from '../../core/time/time';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { ToastService } from '../../shared/feedback/toast.service';
import { EmptyState } from '../../shared/ui/empty-state';
import { Icons } from '../../shared/ui/icons';

type ClipFilter = 'ALL' | 'TO_PICK' | 'HIGHLIGHT' | 'MANUAL' | 'FAILED';
type ClipSort = 'NEWEST' | 'OLDEST' | 'LONGEST';

/**
 * Clip library: every clip cut with FFmpeg (from highlights or by hand), searchable, filterable, playable.
 * New clips are cut in the background, so the page asks for news every second ("polling")
 * until no clip is PENDING or PROCESSING anymore.
 */
@Component({
  selector: 'app-clips',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe, LucideAngularModule, EmptyState],
  templateUrl: './clips.html',
  styleUrl: './clips.scss',
})
export class Clips {
  private readonly api = inject(ClipsApi);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  protected readonly features = inject(ServerFeatures);
  protected readonly icons = Icons;
  protected readonly formatTime = formatTime;
  protected readonly timeAgo = timeAgo;

  protected readonly videos = signal<VideoFile[] | undefined>(undefined); // undefined = loading
  protected readonly clips = signal<Clip[] | undefined>(undefined);
  /** Clips with a vertical version; null until we know. */
  private readonly verticals = signal<Set<string> | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly submitting = signal(false);
  protected readonly formOpen = signal(false);

  // library controls
  protected readonly query = signal('');
  protected readonly filter = signal<ClipFilter>('ALL');
  protected readonly sort = signal<ClipSort>('NEWEST');
  protected readonly filters: { value: ClipFilter; label: string }[] = [
    { value: 'ALL', label: 'All' },
    { value: 'TO_PICK', label: 'To pick' },
    { value: 'HIGHLIGHT', label: 'From highlights' },
    { value: 'MANUAL', label: 'Manual' },
    { value: 'FAILED', label: 'Failed' },
  ];

  // player dialog
  private readonly playerDialog = viewChild<ElementRef<HTMLDialogElement>>('player');
  protected readonly playing = signal<Clip | null>(null);

  // form fields (plain properties: [(ngModel)] writes into them)
  protected video = '';
  protected start = '0:00';
  protected duration = '30';

  protected readonly count = (f: ClipFilter) => (this.clips() ?? []).filter((c) => this.matches(c, f)).length;

  protected readonly visible = computed(() => {
    const q = this.query().trim().toLowerCase();
    const list = (this.clips() ?? [])
      .filter((c) => this.matches(c, this.filter()))
      .filter((c) => !q || c.sourceVideo.toLowerCase().includes(q));
    switch (this.sort()) {
      case 'OLDEST':
        return list.sort((a, b) => a.createdAt.localeCompare(b.createdAt));
      case 'LONGEST':
        return list.sort((a, b) => b.durationSeconds - a.durationSeconds);
      default:
        return list.sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    }
  });

  protected readonly totalSeconds = computed(() =>
    (this.clips() ?? []).filter((c) => c.status === 'READY').reduce((sum, c) => sum + c.durationSeconds, 0),
  );

  /** True while at least one clip is still being cut → keep polling. */
  private readonly working = computed(() =>
    (this.clips() ?? []).some((clip) => clip.status === 'PENDING' || clip.status === 'PROCESSING'),
  );

  private pollTimer: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.pollTimer)); // stop polling when leaving the page
    this.api.videos().subscribe({
      next: (videos) => {
        this.videos.set(videos);
        this.video = videos[0]?.name ?? '';
      },
      error: (err: unknown) => {
        this.videos.set([]);
        this.error.set(errorMessage(err));
      },
    });
    this.refresh();
  }

  protected submit(): void {
    const start = parseTime(this.start);
    const duration = parseTime(this.duration);
    if (start === null || duration === null || duration <= 0) {
      this.error.set('Times look like 95, 1:35 or 1:02:03.');
      return;
    }
    this.error.set(null);
    this.submitting.set(true);
    this.api.create(this.video, start, duration).subscribe({
      next: (clip) => {
        this.submitting.set(false);
        this.formOpen.set(false);
        this.filter.set('ALL');
        this.clips.update((list) => [clip, ...(list ?? [])]); // show it at once as "pending"
        this.schedulePoll();
        this.toast.info('Cutting the clip with FFmpeg…');
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }

  protected async deleteClip(clip: Clip): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'Delete this clip?',
      message: `The MP4 file of ${clip.sourceVideo} (${formatTime(clip.startSeconds)} → ${formatTime(
        clip.startSeconds + clip.durationSeconds,
      )}) is deleted. The source video is not touched.`,
      confirmLabel: 'Delete clip',
      danger: true,
    });
    if (!ok) {
      return;
    }
    this.api.delete(clip.id).subscribe({
      next: () => {
        this.clips.update((list) => (list ?? []).filter((c) => c.id !== clip.id));
        this.toast.success('Clip deleted.');
        if (this.playing()?.id === clip.id) {
          this.closePlayer();
        }
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  protected play(clip: Clip): void {
    this.playing.set(clip);
    this.playerDialog()?.nativeElement.showModal();
  }

  protected closePlayer(): void {
    this.playerDialog()?.nativeElement.close();
  }

  /** Called by the dialog's "close" event (Esc, button, backdrop): stop the video. */
  protected onPlayerClosed(): void {
    this.playing.set(null);
  }

  protected onBackdrop(event: MouseEvent): void {
    if (event.target === event.currentTarget) {
      this.closePlayer();
    }
  }

  protected sizeInMb(video: VideoFile): number {
    return video.sizeBytes / 1_000_000;
  }

  /** Cut, but without a vertical version: waiting for the user's choice. */
  protected toPick(clip: Clip): boolean {
    const verticals = this.verticals();
    return clip.status === 'READY' && verticals !== null && !verticals.has(clip.id);
  }

  private matches(clip: Clip, filter: ClipFilter): boolean {
    switch (filter) {
      case 'TO_PICK':
        return this.toPick(clip);
      case 'HIGHLIGHT':
        return clip.highlightId !== null;
      case 'MANUAL':
        return clip.highlightId === null;
      case 'FAILED':
        return clip.status === 'FAILED';
      default:
        return true;
    }
  }

  private refresh(): void {
    this.api.list().subscribe({
      next: (clips) => {
        const before = new Map((this.clips() ?? []).map((c) => [c.id, c.status]));
        for (const clip of clips) {
          const was = before.get(clip.id);
          if ((was === 'PENDING' || was === 'PROCESSING') && clip.status === 'READY') {
            this.toast.success('Clip ready.');
          } else if ((was === 'PENDING' || was === 'PROCESSING') && clip.status === 'FAILED') {
            this.toast.error('The clip could not be cut.');
          }
        }
        this.clips.set(clips);
        this.schedulePoll();
        this.api.verticals().subscribe({ next: (ids) => this.verticals.set(new Set(ids)), error: () => undefined });
      },
      error: (err: unknown) => {
        this.clips.set([]);
        this.error.set(errorMessage(err));
      },
    });
  }

  private schedulePoll(): void {
    clearTimeout(this.pollTimer);
    if (this.working()) {
      this.pollTimer = setTimeout(() => this.refresh(), 1000);
    }
  }
}
