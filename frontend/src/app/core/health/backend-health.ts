import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';

/** Status reported by Spring Boot Actuator, plus a client-side value when the backend can't be reached. */
export type BackendStatus = 'UP' | 'DOWN' | 'OUT_OF_SERVICE' | 'UNKNOWN' | 'UNREACHABLE';

interface HealthResponse {
  status: Exclude<BackendStatus, 'UNREACHABLE'>;
}

@Injectable({ providedIn: 'root' })
export class BackendHealth {
  private readonly http = inject(HttpClient);

  /** Never errors: any HTTP or network failure is mapped to 'UNREACHABLE'. */
  status(): Observable<BackendStatus> {
    return this.http.get<HealthResponse>('/actuator/health').pipe(
      map((response) => response.status),
      catchError(() => of<BackendStatus>('UNREACHABLE')),
    );
  }
}
