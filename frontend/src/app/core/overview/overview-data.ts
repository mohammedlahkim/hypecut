import { Injectable, inject } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, switchMap } from 'rxjs';

import { ClipsApi } from '../api/clips-api';
import { Clip, Highlight, Stream } from '../api/models';
import { StreamsApi } from '../api/streams-api';

export interface StreamSummary {
  stream: Stream;
  highlights: Highlight[];
  bestScore: number | null;
  watching: boolean;
}

export interface MomentRow {
  highlight: Highlight;
  stream: Stream;
}

export interface OverviewData {
  streams: StreamSummary[];
  /** Every highlight of every stream, newest first. */
  moments: MomentRow[];
  clips: Clip[];
}

/**
 * Everything the Overview shows, built ONLY from the existing endpoints:
 * the stream list, then for each stream its highlights and monitoring status, plus the clip list.
 * (N small requests: fine for a personal tool with a handful of streams.)
 */
@Injectable({ providedIn: 'root' })
export class OverviewDataService {
  private readonly streamsApi = inject(StreamsApi);
  private readonly clipsApi = inject(ClipsApi);

  load(): Observable<OverviewData> {
    return forkJoin({
      streams: this.streamsApi.list(),
      clips: this.clipsApi.list().pipe(catchError(() => of<Clip[]>([]))),
    }).pipe(
      switchMap(({ streams, clips }) => {
        if (streams.length === 0) {
          return of({ streams: [], moments: [], clips });
        }
        const perStream = streams.map((stream) =>
          forkJoin({
            highlights: this.streamsApi.highlights(stream.id).pipe(catchError(() => of<Highlight[]>([]))),
            watching: this.streamsApi.monitoringStatus(stream.id).pipe(
              map((s) => s.active),
              catchError(() => of(false)),
            ),
          }).pipe(
            map(({ highlights, watching }): StreamSummary => ({
              stream,
              highlights,
              watching,
              bestScore: highlights.reduce<number | null>((best, h) => (h.manual ? best : Math.max(best ?? 0, h.hypeScore)), null),
            })),
          ),
        );
        return forkJoin(perStream).pipe(
          map((summaries) => ({
            streams: summaries,
            moments: summaries
              .flatMap((s) => s.highlights.map((highlight) => ({ highlight, stream: s.stream })))
              .sort((a, b) => b.highlight.detectedAt.localeCompare(a.highlight.detectedAt)),
            clips,
          })),
        );
      }),
    );
  }
}
