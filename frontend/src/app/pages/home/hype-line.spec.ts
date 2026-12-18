import { TestBed } from '@angular/core/testing';

import { HypeLine } from './hype-line';

describe('HypeLine', () => {
  it('shows the whole curve and every highlight at once when still', () => {
    const fixture = TestBed.createComponent(HypeLine);
    fixture.componentRef.setInput('still', true);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('svg')?.getAttribute('data-state')).toBe('still');
    expect(el.querySelectorAll('[data-highlight]').length).toBe(4);
  });
});
