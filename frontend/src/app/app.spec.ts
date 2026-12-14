import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { App } from './app';

describe('App', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function renderWithBackendResponse(respond: (req: ReturnType<HttpTestingController['expectOne']>) => void) {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    respond(http.expectOne('/actuator/health'));
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('renders the HYPECUT title', () => {
    const page = renderWithBackendResponse((req) => req.flush({ status: 'UP' }));
    expect(page.querySelector('h1')?.textContent).toBe('HYPECUT');
  });

  it('shows the backend as UP when the health check succeeds', () => {
    const page = renderWithBackendResponse((req) => req.flush({ status: 'UP' }));
    const badge = page.querySelector('.backend-status')!;

    expect(badge.textContent).toContain('Backend: UP');
    expect(badge.classList).toContain('up');
  });

  it('shows the backend as UNREACHABLE when the request fails', () => {
    const page = renderWithBackendResponse((req) => req.error(new ProgressEvent('network error')));
    const badge = page.querySelector('.backend-status')!;

    expect(badge.textContent).toContain('Backend: UNREACHABLE');
    expect(badge.classList).toContain('down');
  });
});
