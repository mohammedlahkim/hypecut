import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { Home } from './home';

describe('Home', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  function render(): HTMLElement {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('names the product in one heading', () => {
    const page = render();
    expect(page.querySelectorAll('h1').length).toBe(1);
    expect(page.querySelector('h1')?.textContent?.trim().length).toBeGreaterThan(0);
  });

  it('tells the story in at least eight sections', () => {
    expect(render().querySelectorAll('main section').length).toBeGreaterThanOrEqual(8);
  });

  it('sends the main action to the dashboard', () => {
    const primary = render().querySelector<HTMLAnchorElement>('main a.btn-primary');
    expect(primary?.getAttribute('href')).toBe('/app');
  });

  it('shows the multi-stream wall with a sample wall and a way to open it', () => {
    const page = render();
    const section = page.querySelector('#wall')!;
    expect(section.querySelector('h2')?.textContent).toContain('wall');
    expect(section.querySelectorAll('.sample-tile').length).toBe(4);
    expect(section.querySelectorAll('.sample-tile.hit').length).toBe(1);
    expect(section.querySelector('a[href="/app/wall"]')).not.toBeNull();
  });

  it('puts the clip recorder right after the opening, with how to use it and what to know', () => {
    const page = render();
    const sections = [...page.querySelectorAll('main > section')];
    expect(sections[1].id).toBe('recorder');
    const section = sections[1];
    expect(section.querySelectorAll('ol.rec-steps > li').length).toBe(4);
    expect(section.querySelectorAll('.rec-facts dt').length).toBe(6);
    expect(section.textContent).toContain('Chrome or Edge');
    expect(section.textContent).toContain('not permission to publish');
    expect(section.querySelector('a[href="/app"]')).not.toBeNull();
    expect(page.querySelector('.hero a[href="#recorder"]')).not.toBeNull();
    expect(page.querySelector('nav[aria-label="Homepage"] a[href="#recorder"]')).not.toBeNull();
  });

  it('explains auto-clip from OBS in three steps, with the clip window', () => {
    const page = render();
    const section = page.querySelector('#auto-clip')!;
    expect(section.querySelector('h2')?.textContent).toContain('OBS');
    expect(section.querySelectorAll('ol.ac-steps > li').length).toBe(3);
    expect(section.querySelector('.ac-window')?.textContent).toContain('30');
  });

  it('lists every feature under the opening, each one leading to the part of the page that shows it', () => {
    const page = render();
    const links = [...page.querySelectorAll<HTMLAnchorElement>('#features a.feature')];
    expect(links.length).toBe(12);
    for (const link of links) {
      expect(page.querySelector(link.getAttribute('href')!), link.textContent ?? '').not.toBeNull();
    }
    for (const id of ['features', 'vertical', 'hype-zone']) {
      expect(page.querySelector(`nav[aria-label="Homepage"] a[href="#${id}"]`)).not.toBeNull();
    }
  });

  it('shows the price list, the free tries, and a way to log in', () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    const section = page.querySelector('#pricing')!;

    expect(section.querySelectorAll('.plan').length).toBe(3);
    expect(section.textContent).toContain('$89.99');
    expect(section.textContent).toContain('15 free tries');
    expect(section.querySelector('a[href="/signup?next=%2Fapp"]')).not.toBeNull();
    expect(page.querySelector('nav[aria-label="Homepage"] a[href="#pricing"]')).not.toBeNull();
    expect(page.querySelector('nav[aria-label="Homepage"] a[href="/login"]')).not.toBeNull();
  });

  it('names the three platforms', () => {
    const text = render().textContent ?? '';
    for (const platform of ['Twitch', 'Kick', 'YouTube']) expect(text).toContain(platform);
  });

  it('labels the demo data as a sample', () => {
    expect(render().textContent).toContain('Sample stream');
  });

  it('works without the backend: makes no request', () => {
    render();
    http.verify();
  });

  it('scores the try-it sliders with the real formula', () => {
    const fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    const messages = page.querySelector<HTMLInputElement>('input[name="try-messages"]')!;
    const chatters = page.querySelector<HTMLInputElement>('input[name="try-chatters"]')!;
    messages.value = '80';
    messages.dispatchEvent(new Event('input'));
    chatters.value = '40';
    chatters.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(page.querySelector('[data-testid="try-score"]')?.textContent?.trim()).toBe('100');
  });
});
