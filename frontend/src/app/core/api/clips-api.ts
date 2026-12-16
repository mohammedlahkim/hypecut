import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Clip, VideoFile } from './models';

/** REST calls of the clips page. FFmpeg runs on the backend: here we only ask and check. */
@Injectable({ providedIn: 'root' })
export class ClipsApi {
  private readonly http = inject(HttpClient);

  videos(): Observable<VideoFile[]> {
    return this.http.get<VideoFile[]>('/api/videos');
  }

  list(): Observable<Clip[]> {
    return this.http.get<Clip[]>('/api/clips');
  }

  /** Answers at once with a PENDING clip (HTTP 202); the cut happens in the background. */
  create(video: string, startSeconds: number, durationSeconds: number): Observable<Clip> {
    return this.http.post<Clip>('/api/clips', { video, startSeconds, durationSeconds });
  }
}
