import { Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { Platform } from '../core/api/models';
import { StreamsApi, errorMessage } from '../core/api/streams-api';
import { Icons } from '../shared/ui/icons';
import { PlatformBadge } from '../shared/ui/platform-badge';

/** Which platform a pasted link belongs to (only for the live hint; the backend does the real parsing). */
export function detectPlatform(url: string): Platform | null {
  const u = url.trim().toLowerCase();
  if (/(^|\/\/|\.)twitch\.tv\//.test(u)) return 'TWITCH';
  if (/(^|\/\/|\.)kick\.com\//.test(u)) return 'KICK';
  if (/(^|\/\/|\.)(youtube\.com|youtu\.be)\//.test(u)) return 'YOUTUBE';
  return null;
}

/**
 * "Analyze a stream" modal, opened from the top bar on any page.
 * Native <dialog>: focus trap, Esc to close and accessibility come for free.
 */
import { ToastService } from '../shared/feedback/toast.service';

@Component({
  selector: 'hc-analyze-dialog',
  imports: [FormsModule, LucideAngularModule, PlatformBadge, RouterLink],
  templateUrl: './analyze-dialog.html',
  styleUrl: './analyze-dialog.scss',
})
export class AnalyzeDialog {
  private readonly api = inject(StreamsApi);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly icons = Icons;
  protected readonly url = signal('');
  protected readonly platform = computed(() => detectPlatform(this.url()));
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly alreadyExists = signal(false);

  open(): void {
    this.url.set('');
    this.error.set(null);
    this.alreadyExists.set(false);
    this.dialog().nativeElement.showModal();
  }

  protected close(): void {
    this.dialog().nativeElement.close();
  }

  /** A click on the dark backdrop (outside the panel) closes the dialog. */
  protected backdropClick(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement) {
      this.close();
    }
  }

  protected submit(): void {
    const url = this.url().trim();
    if (!url) {
      return;
    }
    this.submitting.set(true);
    this.error.set(null);
    this.alreadyExists.set(false);
    this.api.createFromUrl(url).subscribe({
      next: (stream) => {
        this.submitting.set(false);
        this.close();
        this.toast.success(`${stream.title ?? stream.externalId} added. Click “Watch the chat” to start.`);
        this.router.navigate(['/app/streams', stream.id]);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (err instanceof HttpErrorResponse && err.status === 409) {
          this.alreadyExists.set(true);
        } else {
          this.error.set(errorMessage(err));
        }
      },
    });
  }
}
