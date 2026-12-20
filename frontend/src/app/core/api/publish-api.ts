import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Publication, PublishAccount, PublishPlatform, PublishPrivacy } from './models';

/** Posting the vertical videos to YouTube Shorts and TikTok. */
@Injectable({ providedIn: 'root' })
export class PublishApi {
  private readonly http = inject(HttpClient);

  accounts(): Observable<PublishAccount[]> {
    return this.http.get<PublishAccount[]>('/api/publish/accounts');
  }

  /** Not an API call: the browser opens it and goes to the platform's own page. */
  loginUrl(platform: PublishPlatform): string {
    return `/api/publish/${platform.toLowerCase()}/login`;
  }

  disconnect(platform: PublishPlatform): Observable<void> {
    return this.http.delete<void>(`/api/publish/${platform.toLowerCase()}/connection`);
  }

  list(clipId: string): Observable<Publication[]> {
    return this.http.get<Publication[]>(`/api/clips/${clipId}/publications`);
  }

  /** Answers at once (202): the video is sent in the background. */
  publish(
    clipId: string,
    video: { platform: PublishPlatform; title: string; description: string; privacy: PublishPrivacy },
  ): Observable<Publication> {
    return this.http.post<Publication>(`/api/clips/${clipId}/publications`, video);
  }
}
