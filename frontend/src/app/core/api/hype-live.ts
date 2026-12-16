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
    return new Observable<LiveEvent>((subscriber) => {
      const source = new EventSource(`/api/streams/${streamId}/hype/live`);

      source.addEventListener('connected', () => subscriber.next({ type: 'connected' }));
      source.addEventListener('hype', (event) =>
        subscriber.next({ type: 'hype', result: JSON.parse((event as MessageEvent<string>).data) }),
      );
      source.onerror = () => subscriber.next({ type: 'reconnecting' }); // EventSource retries on its own

      return () => source.close(); // called on unsubscribe (page left)
    });
  }
}
