import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { BackendHealth, BackendStatus } from './backend-health';

describe('BackendHealth', () => {
  let service: BackendHealth;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(BackendHealth);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify()); // fails if an unexpected request was made

  it('returns the status reported by the actuator', () => {
    let result: BackendStatus | undefined;
    service.status().subscribe((status) => (result = status));

    http.expectOne('/actuator/health').flush({ status: 'UP' });

    expect(result).toBe('UP');
  });

  it('maps an HTTP error to UNREACHABLE instead of throwing', () => {
    let result: BackendStatus | undefined;
    service.status().subscribe((status) => (result = status));

    http.expectOne('/actuator/health').flush('Bad Gateway', { status: 502, statusText: 'Bad Gateway' });

    expect(result).toBe('UNREACHABLE');
  });
});
