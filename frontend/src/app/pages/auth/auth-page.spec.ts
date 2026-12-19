import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthPage } from './auth-page';

describe('AuthPage', () => {
  let http: HttpTestingController;

  function render(mode: 'login' | 'signup', next?: string) {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(AuthPage);
    fixture.componentRef.setInput('mode', mode);
    if (next) fixture.componentRef.setInput('next', next);
    fixture.detectChanges();
    return fixture;
  }

  async function fill(fixture: ReturnType<typeof render>, email: string, password: string) {
    await fixture.whenStable(); // ngModel connects its inputs asynchronously
    const page = fixture.nativeElement as HTMLElement;
    const type = (selector: string, value: string) => {
      const input = page.querySelector<HTMLInputElement>(selector)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    type('input[type=email]', email);
    type('input[type=password]', password);
    await fixture.whenStable();
    page.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    fixture.detectChanges();
  }

  it('logs in and goes back where the user wanted to go', async () => {
    const fixture = render('login', '/app/wall');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await fill(fixture, 'me@example.com', 'my password');
    const request = http.expectOne('/api/auth/login');
    expect(request.request.body).toEqual({ email: 'me@example.com', password: 'my password' });
    request.flush({ id: '1', email: 'me@example.com', pro: false, freeTriesLeft: 3 });

    expect(navigate).toHaveBeenCalledWith('/app/wall');
  });

  it('shows the server answer when the password is wrong', async () => {
    const fixture = render('login');

    await fill(fixture, 'me@example.com', 'wrong one');
    http.expectOne('/api/auth/login').flush({ detail: 'Wrong email or password' }, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('Wrong email or password');
  });

  it('refuses a short password at signup before asking the server', async () => {
    const fixture = render('signup');

    await fill(fixture, 'new@example.com', 'short');
    http.expectNone('/api/auth/signup');

    expect((fixture.nativeElement as HTMLElement).querySelector('[role=alert]')?.textContent).toContain('8 characters');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('first 3 streams are free');
  });
});
