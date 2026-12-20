import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { AppShell } from './app-shell';

describe('AppShell', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppShell],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /** The health check starts on a timer (0 ms, then every 15 s): let it fire, answer it, render. */
  async function renderWithBackendResponse(respond: (req: ReturnType<HttpTestingController['expectOne']>) => void) {
    const fixture = TestBed.createComponent(AppShell);
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve));
    respond(http.expectOne('/actuator/health'));
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('renders the brand and the main navigation', async () => {
    const page = await renderWithBackendResponse((req) => req.flush({ status: 'UP' }));

    expect(page.querySelector('.wordmark')?.textContent).toBe('HYPECLUTCH');
    const links = [...page.querySelectorAll('nav[aria-label="Main"] a')].map((a) => a.textContent?.trim());
    expect(links).toEqual(['Overview', 'Streams', 'Wall', 'Hype Zone', 'Clips', 'Settings']);
  });

  it('shows the backend as online when the health check succeeds', async () => {
    const page = await renderWithBackendResponse((req) => req.flush({ status: 'UP' }));
    const status = page.querySelector('.status')!;

    expect(status.getAttribute('data-state')).toBe('up');
    expect(status.textContent).toContain('Online');
  });

  it('shows the backend as unreachable when the request fails', async () => {
    const page = await renderWithBackendResponse((req) => req.error(new ProgressEvent('network error')));
    const status = page.querySelector('.status')!;

    expect(status.getAttribute('data-state')).toBe('down');
    expect(status.textContent).toContain('Unreachable');
  });

  it('skip link moves focus to the page content instead of leaving the dashboard', async () => {
    const page = await renderWithBackendResponse((req) => req.flush({ status: 'UP' }));
    document.body.appendChild(page);
    const skip = page.querySelector<HTMLAnchorElement>('.skip-link')!;
    const click = new MouseEvent('click', { bubbles: true, cancelable: true });

    skip.dispatchEvent(click);

    expect(click.defaultPrevented).toBe(true); // "#main-content" would resolve against <base href="/"> = the homepage
    expect(document.activeElement?.id).toBe('main-content');
    page.remove();
  });
});
