import { Component, DestroyRef, ElementRef, OnInit, computed, inject, input, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';
import { forkJoin } from 'rxjs';

import { ClipsApi } from '../../core/api/clips-api';
import { CaptionLine, CaptionLook, Clip, VerticalClip, VerticalLayout } from '../../core/api/models';
import { errorMessage } from '../../core/api/streams-api';
import { formatTime } from '../../core/time/time';
import { ConfirmService } from '../../shared/feedback/confirm.service';
import { ToastService } from '../../shared/feedback/toast.service';
import { Icons } from '../../shared/ui/icons';
import { COLORS, POSITIONS, STYLES, captionTop, spokenWord, words } from './caption-look';
import { PublishPanel } from './publish-panel';
import { Box, CAMERA_HEIGHT, cameraBox, gameBox, moved } from './vertical-geometry';

const POLL_MS = 1500;
/** The hook is only shown at the start (AssWriter on the backend). */
const HOOK_SECONDS = 5;
/** Shortest video (Trim on the backend). */
const MIN_SECONDS = 1;

/**
 * Editor of the vertical version of a clip. On the left the original picture with the parts that are kept, on the
 * right the result: the real video, or a live preview as soon as something was changed.
 */
@Component({
  selector: 'app-vertical-editor',
  imports: [FormsModule, RouterLink, LucideAngularModule, PublishPanel],
  templateUrl: './vertical-editor.html',
  styleUrl: './vertical-editor.scss',
})
export class VerticalEditor implements OnInit {
  /** Clip id, from the address. */
  readonly id = input.required<string>();

  private readonly api = inject(ClipsApi);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly icons = Icons;
  protected readonly formatTime = formatTime;
  protected readonly styles = STYLES;
  protected readonly colors = COLORS;
  protected readonly positions = POSITIONS;

  protected readonly clip = signal<Clip | null>(null);
  protected readonly saved = signal<VerticalClip | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly sending = signal(false);

  // what the user is choosing
  protected readonly layout = signal<VerticalLayout>({ mode: 'CROP', cropX: 0.5, camX: 0, camY: 0, camWidth: 0.25 });
  protected readonly hook = signal<string | null>(null);
  protected readonly captionsOn = signal(true);
  protected readonly lines = signal<CaptionLine[] | null>(null);
  protected readonly look = signal<CaptionLook>({ style: 'POP', color: 'GREEN', position: 'BOTTOM' });
  protected readonly forChannel = signal(false);
  protected readonly trimStart = signal(0);
  /** null = until the end of the clip. */
  protected readonly trimEnd = signal<number | null>(null);
  protected readonly duration = computed(() => this.clip()?.durationSeconds ?? 0);
  protected readonly end = computed(() => this.trimEnd() ?? this.duration());
  protected readonly trimmed = computed(() => this.trimStart() > 0 || this.trimEnd() !== null);

  protected readonly working = computed(() => ['PENDING', 'PROCESSING'].includes(this.saved()?.status ?? ''));
  protected readonly changed = computed(() => {
    const saved = this.saved();
    return (
      !!saved &&
      choices(saved.layout, saved.hook, saved.captionsOn, saved.lines, saved.trimStart, saved.trimEnd, saved.look) !==
        choices(this.layout(), this.hook(), this.captionsOn(), this.lines(), this.trimStart(), this.trimEnd(), this.look())
    );
  });
  /** A note or a failure can be solved by trying again without changing anything. */
  protected readonly canSave = computed(() => {
    const saved = this.saved();
    if (!saved || this.working() || this.sending()) return false;
    return this.changed() || this.forChannel() || saved.status !== 'READY' || saved.note !== null;
  });

  // source video
  private readonly video = viewChild<ElementRef<HTMLVideoElement>>('source');
  private readonly canvas = viewChild<ElementRef<HTMLCanvasElement>>('preview');
  protected readonly aspect = signal(16 / 9);
  protected readonly time = signal(0);
  protected readonly playing = signal(false);
  protected readonly game = computed(() => gameBox(this.layout(), this.aspect()));
  protected readonly camera = computed(() => cameraBox(this.layout(), this.aspect()));
  protected readonly shownHook = computed(() => {
    const since = this.time() - this.trimStart();
    return since >= 0 && since < HOOK_SECONDS ? (this.hook() ?? '').trim() : '';
  });
  private readonly shownLine = computed(() =>
    this.captionsOn() ? (this.lines() ?? []).find((l) => this.time() >= l.start && this.time() < l.end && l.text.trim()) : undefined,
  );
  protected readonly shownWords = computed(() => {
    const line = this.shownLine();
    return line ? words(line) : [];
  });
  protected readonly spoken = computed(() => {
    const line = this.shownLine();
    return line && this.look().style !== 'CLASSIC' ? spokenWord(line, this.time()) : -1;
  });
  protected readonly captionTop = computed(() => captionTop(this.look(), this.hook() ?? '', this.layout().mode));
  protected readonly color = computed(() => COLORS.find((c) => c.value === this.look().color)!);
  /** Captions made before the words were timed: the animation is only a guess. */
  protected readonly guessed = computed(
    () => this.look().style !== 'CLASSIC' && this.captionsOn() && (this.lines() ?? []).some((line) => !line.words),
  );

  private poll: ReturnType<typeof setTimeout> | undefined;
  private frame = 0;
  private drag: { what: 'game' | 'camera'; x: number; y: number; from: VerticalLayout; width: number; height: number } | null = null;

  ngOnInit(): void {
    this.destroyRef.onDestroy(() => {
      clearTimeout(this.poll);
      cancelAnimationFrame(this.frame);
    });
    forkJoin([this.api.get(this.id()), this.api.vertical(this.id())]).subscribe({
      next: ([clip, vertical]) => {
        this.clip.set(clip);
        this.show(vertical);
        if (!this.destroyRef.destroyed) this.draw();
      },
      error: (err: unknown) => this.error.set(errorMessage(err)),
    });
  }

  // ---------- choices ----------

  protected set(change: Partial<VerticalLayout>): void {
    this.layout.update((layout) => ({ ...layout, ...change }));
  }

  protected setLook(change: Partial<CaptionLook>): void {
    this.look.update((look) => ({ ...look, ...change }));
  }

  protected setLine(index: number, text: string): void {
    this.lines.update((lines) => (lines ?? []).map((line, i) => (i === index ? { ...line, text } : line)));
  }

  /** Moves the start or the end, and shows the picture there. */
  protected setTrim(what: 'start' | 'end', seconds: number, input?: HTMLInputElement): void {
    if (what === 'start') {
      this.trimStart.set(tenths(Math.max(0, Math.min(seconds, this.end() - MIN_SECONDS))));
    } else {
      const end = tenths(Math.max(seconds, this.trimStart() + MIN_SECONDS));
      this.trimEnd.set(end > this.duration() - 0.1 ? null : end); // the slider moves by 0.1 and may not reach the very end
    }
    const value = what === 'start' ? this.trimStart() : this.end();
    if (input) input.value = String(value); // the handle may have been stopped before where it was dragged
    this.video()?.nativeElement.pause();
    this.seek(value);
  }

  protected resetTrim(): void {
    this.trimStart.set(0);
    this.trimEnd.set(null);
  }

  protected isCut(line: CaptionLine): boolean {
    return line.end <= this.trimStart() || line.start >= this.end();
  }

  protected async listenAgain(): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'Write the captions again?',
      message: 'The time of each word will be exact. The corrections you made to the captions will be lost.',
      confirmLabel: 'Listen again',
    });
    if (ok && !this.working() && !this.sending()) this.send(true);
  }

  protected save(): void {
    if (this.canSave()) this.send(false);
  }

  private send(listenAgain: boolean): void {
    const forChannel = this.forChannel();
    this.error.set(null);
    this.sending.set(true);
    this.api
      .saveVertical(this.id(), {
        layout: this.layout(),
        hook: this.hook(),
        captionsOn: this.captionsOn(),
        lines: this.lines(),
        forChannel,
        trimStart: this.trimStart(),
        trimEnd: this.trimEnd(),
        look: this.look(),
        listenAgain,
      })
      .subscribe({
        next: (vertical) => {
          this.sending.set(false);
          this.forChannel.set(false);
          if (forChannel) this.toast.success('Layout and caption style kept for the next clips of this channel.');
          this.show(vertical);
        },
        error: (err: unknown) => {
          this.sending.set(false);
          this.error.set(errorMessage(err));
        },
      });
  }

  /** Puts what the server has in the form, and asks again until the video is made. */
  private show(vertical: VerticalClip): void {
    const wasWorking = this.working();
    this.saved.set(vertical);
    this.layout.set(vertical.layout);
    this.hook.set(vertical.hook);
    this.captionsOn.set(vertical.captionsOn);
    this.lines.set(vertical.lines);
    this.trimStart.set(vertical.trimStart);
    this.trimEnd.set(vertical.trimEnd);
    this.look.set(vertical.look);
    if (wasWorking && vertical.status === 'READY') this.toast.success('Your vertical video is ready.');
    clearTimeout(this.poll);
    if (this.working() && !this.destroyRef.destroyed) this.poll = setTimeout(() => this.refresh(), POLL_MS);
  }

  private refresh(): void {
    this.api.vertical(this.id()).subscribe({
      next: (vertical) => this.show(vertical),
      error: (err: unknown) => {
        this.error.set(errorMessage(err));
        if (!this.destroyRef.destroyed) this.poll = setTimeout(() => this.refresh(), POLL_MS * 4); // e.g. the backend restarts
      },
    });
  }

  // ---------- source video ----------

  protected onSize(video: HTMLVideoElement): void {
    if (video.videoWidth && video.videoHeight) this.aspect.set(video.videoWidth / video.videoHeight);
  }

  protected togglePlay(): void {
    const video = this.video()?.nativeElement;
    if (!video) return;
    if (!video.paused) {
      video.pause();
      return;
    }
    if (video.currentTime < this.trimStart() || video.currentTime >= this.end() - 0.1) this.seek(this.trimStart());
    void video.play();
  }

  /** Plays only the part that is kept. */
  protected onTime(video: HTMLVideoElement): void {
    this.time.set(video.currentTime);
    if (!video.paused && this.trimEnd() !== null && video.currentTime >= this.end()) {
      video.pause();
      this.seek(this.trimStart());
    }
  }

  protected seek(seconds: number): void {
    const video = this.video()?.nativeElement;
    if (video) video.currentTime = seconds;
    this.time.set(seconds);
  }

  // ---------- moving the boxes ----------

  protected startDrag(event: PointerEvent, what: 'game' | 'camera', picture: HTMLElement): void {
    if (this.working()) return;
    event.preventDefault();
    (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
    const { width, height } = picture.getBoundingClientRect();
    this.drag = { what, x: event.clientX, y: event.clientY, from: this.layout(), width, height };
  }

  protected onDrag(event: PointerEvent): void {
    const d = this.drag;
    if (!d) return;
    this.layout.set(moved(d.from, d.what, (event.clientX - d.x) / d.width, (event.clientY - d.y) / d.height, this.aspect()));
  }

  protected endDrag(): void {
    this.drag = null;
  }

  // ---------- live preview ----------

  /** Copies the kept parts of the playing video to the canvas, on every frame of the screen. */
  private draw(): void {
    this.frame = requestAnimationFrame(() => this.draw());
    const canvas = this.canvas()?.nativeElement;
    const video = this.video()?.nativeElement;
    if (video && !video.paused) this.onTime(video); // timeupdate comes 4 times a second: too slow for the words
    if (!canvas || !video || video.readyState < 2) return;
    const context = canvas.getContext('2d');
    if (!context) return;
    const { videoWidth, videoHeight } = video;
    const copy = (box: Box, top: number, height: number) =>
      context.drawImage(
        video,
        box.x * videoWidth,
        box.y * videoHeight,
        box.width * videoWidth,
        box.height * videoHeight,
        0,
        top * canvas.height,
        canvas.width,
        height * canvas.height,
      );
    if (this.layout().mode === 'FACECAM') {
      copy(this.camera(), 0, CAMERA_HEIGHT);
      copy(this.game(), CAMERA_HEIGHT, 1 - CAMERA_HEIGHT);
    } else {
      copy(this.game(), 0, 1);
    }
  }
}

/** Everything the user can change, as one comparable text. */
function choices(layout: VerticalLayout, hook: string | null, captionsOn: boolean, lines: CaptionLine[] | null, trimStart: number, trimEnd: number | null, look: CaptionLook): string {
  const { mode, cropX, camX, camY, camWidth } = layout;
  return JSON.stringify([mode, cropX, camX, camY, camWidth, hook, captionsOn, (lines ?? []).map((l) => l.text), trimStart, trimEnd, look.style, look.color, look.position]);
}

function tenths(seconds: number): number {
  return Math.round(seconds * 10) / 10;
}
