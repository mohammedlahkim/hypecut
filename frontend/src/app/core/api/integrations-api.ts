import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Integrations, TwitchStatus } from './models';

@Injectable({ providedIn: 'root' })
export class IntegrationsApi {
  private readonly http = inject(HttpClient);

  /** The Twitch login page is opened by a normal link (full page): Twitch then sends the browser back. */
  readonly twitchLoginUrl = '/api/twitch/login';

  get(): Observable<Integrations> {
    return this.http.get<Integrations>('/api/integrations');
  }

  setTwitchAutoClip(enabled: boolean): Observable<TwitchStatus> {
    return this.http.put<TwitchStatus>('/api/twitch/auto-clip', { enabled });
  }

  disconnectTwitch(): Observable<TwitchStatus> {
    return this.http.delete<TwitchStatus>('/api/twitch/connection');
  }
}
