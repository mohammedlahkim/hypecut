import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { HypeResult } from './models';

export type LiveEvent = { type: 'connected' } | { type: 'hype'; result: HypeResult } | { type: 'reconnecting' };

/**
 * Listens to the backend's Server-Sent Events for one stream.
 * EventSource is built into every browser: it keeps the HTTP connection open and reconnects by itself.
 * Wrapped in an Observable so the connection closes automatically when the page unsubscribes.
 */
@Injectable({ providedIn: 'root' })
export class HypeLive {
  connect(streamId: string): Observable<LiveEvent> {
    return this.open(`/api/streams/${streamId}/hype/live`);
  }

  /**
   * The scores of EVERY watched stream on one connection (the multi-stream wall).
   * Browsers allow about 6 open connections per server: one per tile would freeze the rest of the app.
   */
  connectAll(): Observable<LiveEvent> {
    return this.open('/api/hype/live');
  }

  private open(url: string): Observable<LiveEvent> {
    return new Observable<LiveEvent>((subscriber) => {
      const source = new EventSource(url);

      source.addEventListener('connected', () => subscriber.next({ type: 'connected' }));
      source.addEventListener('hype', (event) =>
        subscriber.next({ type: 'hype', result: JSON.parse((event as MessageEvent<string>).data) }),
      );
      source.onerror = () => subscriber.next({ type: 'reconnecting' }); // EventSource retries on its own

      return () => source.close(); // called on unsubscribe (page left)
    });
  }
}
