import { ComponentFixture, TestBed } from '@angular/core/testing';

import { HeroScene } from './hero-scene';

describe('HeroScene', () => {
  let fixture: ComponentFixture<HeroScene>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [HeroScene] }).compileComponents();
    fixture = TestBed.createComponent(HeroScene);
  });

  it('shows a static drawing and never loads 3D when still', async () => {
    fixture.componentRef.setInput('still', true);
    fixture.detectChanges();
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('svg.fallback')).toBeTruthy();
    expect(el.getAttribute('aria-hidden')).toBe('true');
    expect(fixture.componentInstance.mode()).toBe('still');
  });
});
