import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { Highlight, MomentAction, MonitoringStatus, Page, ProblemDetail, Stream, Tuning } from './models';

/** Every REST call of the dashboard, in one place. Paths start with /api: the dev proxy forwards them to :8080. */
@Injectable({ providedIn: 'root' })
export class StreamsApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Stream[]> {
    return this.http
      .get<Page<Stream>>('/api/streams', { params: { size: 100 } })
      .pipe(map((page) => page.content));
  }

  get(id: string): Observable<Stream> {
    return this.http.get<Stream>(`/api/streams/${id}`);
  }

  createFromUrl(url: string): Observable<Stream> {
    return this.http.post<Stream>('/api/streams/from-url', { url });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/streams/${id}`);
  }

  /** "This video of the videos folder is my recording of this stream, it started at startedAt (ISO)". */
  attachRecording(id: string, video: string, startedAt: string): Observable<Stream> {
    return this.http.put<Stream>(`/api/streams/${id}/recording`, { video, startedAt });
  }

  /** Turns the automatic clips from the OBS recording on or off for this stream. */
  setObsAutoClip(id: string, enabled: boolean): Observable<Stream> {
    return this.http.put<Stream>(`/api/streams/${id}/obs-auto-clip`, { enabled });
  }

  setMomentAction(id: string, action: MomentAction): Observable<Stream> {
    return this.http.put<Stream>(`/api/streams/${id}/moment-action`, { action });
  }

  /** Marks the last 30 seconds. recorder = the clip recorder is filming, its video will follow. */
  clipNow(id: string, recorder: boolean): Observable<Highlight> {
    return this.http.post<Highlight>(`/api/streams/${id}/clip-now`, null, { params: { recorder } });
  }

  /** Thumbs up (true), down (false), or null to take it back. */
  rate(highlightId: string, good: boolean | null): Observable<Highlight> {
    return this.http.put<Highlight>(`/api/highlights/${highlightId}/rating`, { good });
  }

  tuning(id: string): Observable<Tuning> {
    return this.http.get<Tuning>(`/api/streams/${id}/tuning`);
  }

  detachRecording(id: string): Observable<Stream> {
    return this.http.delete<Stream>(`/api/streams/${id}/recording`);
  }

  highlights(streamId: string): Observable<Highlight[]> {
    return this.http.get<Highlight[]>(`/api/streams/${streamId}/highlights`);
  }

  monitoringStatus(streamId: string): Observable<MonitoringStatus> {
    return this.http.get<MonitoringStatus>(`/api/streams/${streamId}/monitoring`);
  }

  startMonitoring(streamId: string): Observable<MonitoringStatus> {
    return this.http.post<MonitoringStatus>(`/api/streams/${streamId}/monitoring`, null);
  }

  stopMonitoring(streamId: string): Observable<MonitoringStatus> {
    return this.http.delete<MonitoringStatus>(`/api/streams/${streamId}/monitoring`);
  }
}

/** Turns any HTTP error into a sentence we can show to the user. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const problem = error.error as ProblemDetail | null;
    if (problem?.detail) {
      return problem.detail;
    }
    if (error.status === 0) {
      return 'The backend cannot be reached. Is it running?';
    }
    return `Request failed (${error.status})`;
  }
  return 'Unexpected error';
}
