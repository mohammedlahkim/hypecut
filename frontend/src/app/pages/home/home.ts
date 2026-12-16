import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

import { Stream } from '../../core/api/models';
import { StreamsApi, errorMessage } from '../../core/api/streams-api';

/** Landing page: paste a stream URL, see the streams already tracked. */
@Component({
  selector: 'app-home',
  imports: [FormsModule, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly api = inject(StreamsApi);
  private readonly router = inject(Router);

  protected url = '';
  protected readonly streams = signal<Stream[] | undefined>(undefined); // undefined = loading
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.loadStreams();
  }

  protected submit(): void {
    if (!this.url.trim()) {
      return;
    }
    this.submitting.set(true);
    this.error.set(null);
    this.api.createFromUrl(this.url.trim()).subscribe({
      next: (stream) => this.router.navigate(['/streams', stream.id]),
      error: (err: unknown) => {
        this.submitting.set(false);
        if (err instanceof HttpErrorResponse && err.status === 409) {
          this.error.set('This stream is already in your list below.');
          this.loadStreams();
        } else {
          this.error.set(errorMessage(err));
        }
      },
    });
  }

  private loadStreams(): void {
    this.api.list().subscribe({
      next: (streams) => this.streams.set(streams),
      error: (err: unknown) => {
        this.streams.set([]);
        this.error.set(errorMessage(err));
      },
    });
  }
}
