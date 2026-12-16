import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ClipsApi } from '../../core/api/clips-api';
import { Clip, VideoFile } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { formatTime, parseTime } from '../../core/time/time';

/**
 * Clips page: choose a video, a start and a length → the backend cuts it with FFmpeg.
 * The cut runs in the background, so the page asks for news every second ("polling")
 * until no clip is PENDING or PROCESSING anymore.
 */
@Component({
  selector: 'app-clips',
  imports: [FormsModule, DatePipe, DecimalPipe],
  templateUrl: './clips.html',
  styleUrl: './clips.scss',
})
export class Clips {
  private readonly api = inject(ClipsApi);

  protected readonly videos = signal<VideoFile[] | undefined>(undefined); // undefined = loading
  protected readonly clips = signal<Clip[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly submitting = signal(false);

  // form fields (plain properties: [(ngModel)] writes into them)
  protected video = '';
  protected start = '0:00';
  protected duration = '30';

  /** True while at least one clip is still being cut → keep polling. */
  private readonly working = computed(() =>
    this.clips().some((clip) => clip.status === 'PENDING' || clip.status === 'PROCESSING'),
  );

  private pollTimer: ReturnType<typeof setTimeout> | undefined;

  protected readonly formatTime = formatTime;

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
        this.clips.update((list) => [clip, ...list]); // show it at once as "pending"
        this.schedulePoll();
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.error.set(errorMessage(err));
      },
    });
  }

  protected deleteClip(clip: Clip): void {
    if (!confirm('Delete this clip and its file?')) {
      return;
    }
    this.api.delete(clip.id).subscribe({
      next: () => this.clips.update((list) => list.filter((c) => c.id !== clip.id)),
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  protected sizeInMb(video: VideoFile): number {
    return video.sizeBytes / 1_000_000;
  }

  private refresh(): void {
    this.api.list().subscribe({
      next: (clips) => {
        this.clips.set(clips);
        this.schedulePoll();
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  private schedulePoll(): void {
    clearTimeout(this.pollTimer);
    if (this.working()) {
      this.pollTimer = setTimeout(() => this.refresh(), 1000);
    }
  }
}
