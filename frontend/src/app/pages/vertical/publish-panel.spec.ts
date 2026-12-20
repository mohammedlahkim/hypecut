import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { expect, it, vi } from 'vitest';

import { PublishApi } from '../../core/api/publish-api';
import { PublishPanel } from './publish-panel';

function setup(youtube: boolean, configured = true) {
  const publish = vi.fn((..._: unknown[]) => of({ id: 'p', platform: 'YOUTUBE', status: 'DONE', url: 'https://www.youtube.com/shorts/x', message: null, createdAt: '' }));
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: PublishApi, useValue: { accounts: () => of([{ platform: 'YOUTUBE', configured, connected: youtube }]), list: () => of([]), publish } },
    ],
  });
  const fixture = TestBed.createComponent(PublishPanel);
  fixture.componentRef.setInput('clipId', 'c1');
  fixture.componentRef.setInput('hook', 'No way!');
  fixture.detectChanges();
  return { fixture, el: fixture.nativeElement as HTMLElement, publish };
}

it('posts with the hook as title, privately unless the user chooses otherwise', () => {
  const { fixture, el, publish } = setup(true);
  el.querySelector<HTMLButtonElement>('[data-platform="YOUTUBE"]')!.click();
  fixture.detectChanges();
  expect(publish).toHaveBeenCalledWith('c1', { platform: 'YOUTUBE', title: 'No way!', description: '', privacy: 'PRIVATE' });
  expect(el.querySelector('ul a')?.getAttribute('href')).toBe('https://www.youtube.com/shorts/x');
});

it('offers to connect an account, and stays hidden where posting is not set up', () => {
  expect(setup(false).el.textContent).toContain('Connect YouTube or TikTok');
  TestBed.resetTestingModule();
  expect(setup(false, false).el.textContent?.trim()).toBe('');
});
