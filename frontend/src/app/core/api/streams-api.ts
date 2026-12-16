import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { Highlight, MonitoringStatus, Page, ProblemDetail, Stream } from './models';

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
