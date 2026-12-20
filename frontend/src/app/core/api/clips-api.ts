import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { RecordedMoment } from '../recorder/rolling-recorder';
import { Clip, VerticalClip, VerticalRequest, VideoFile } from './models';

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

  /** Clips cut from the highlights of one stream. */
  listForStream(streamId: string): Observable<Clip[]> {
    return this.http.get<Clip[]>('/api/clips', { params: { streamId } });
  }

  /** Cuts a highlight out of the stream's linked recording (asking twice returns the same clip). */
  clipHighlight(highlightId: string): Observable<Clip> {
    return this.http.post<Clip>(`/api/highlights/${highlightId}/clip`, null);
  }

  /** Sends the moment filmed by the clip recorder; the backend cuts it like any other clip. */
  clipRecording(highlightId: string, moment: RecordedMoment): Observable<Clip> {
    return this.http.post<Clip>(`/api/highlights/${highlightId}/recording`, moment.video, {
      params: { startSeconds: moment.startSeconds.toFixed(2), durationSeconds: moment.durationSeconds.toFixed(2) },
      headers: { 'Content-Type': 'video/webm' },
    });
  }

  get(id: string): Observable<Clip> {
    return this.http.get<Clip>(`/api/clips/${id}`);
  }

  /** Ids of the clips that have a vertical version. */
  verticals(): Observable<string[]> {
    return this.http.get<string[]>('/api/verticals');
  }

  vertical(id: string): Observable<VerticalClip> {
    return this.http.get<VerticalClip>(`/api/clips/${id}/vertical`);
  }

  /** Saves the choices; the backend makes the video again in the background. */
  saveVertical(id: string, request: VerticalRequest): Observable<VerticalClip> {
    return this.http.put<VerticalClip>(`/api/clips/${id}/vertical`, request);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/clips/${id}`);
  }

  /** Answers at once with a PENDING clip (HTTP 202); the cut happens in the background. */
  create(video: string, startSeconds: number, durationSeconds: number): Observable<Clip> {
    return this.http.post<Clip>('/api/clips', { video, startSeconds, durationSeconds });
  }
}
