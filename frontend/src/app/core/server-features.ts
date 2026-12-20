import { Injectable, inject, signal } from '@angular/core';

import { IntegrationsApi } from './api/integrations-api';

/** What this HYPECLUTCH can do: on the user's own computer it reads recordings of a folder, on a server it cannot. */
@Injectable({ providedIn: 'root' })
export class ServerFeatures {
  private readonly api = inject(IntegrationsApi);

  readonly localVideos = signal(true);
  /** Clips are deleted after this many days, 0 = never. */
  readonly keepClipsDays = signal(0);

  constructor() {
    this.load();
  }

  private load(): void {
    this.api.get().subscribe({
      next: (i) => {
        this.localVideos.set(i.localVideos);
        this.keepClipsDays.set(i.keepClipsDays);
      },
      error: () => undefined, // the page itself says when the backend is down
    });
  }
}
