import { Component, inject, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../shared/ui/icons';
import { PageHeader } from './page-header';

/** Page title + breadcrumbs on the left, "Analyze a stream" on the right. */
@Component({
  selector: 'hc-topbar',
  imports: [RouterLink, LucideAngularModule],
  template: `
    <button class="btn-ghost btn-icon menu" (click)="openMenu.emit()" aria-label="Open menu">
      <lucide-icon [img]="icons.Menu" [size]="18" />
    </button>

    <div class="heading">
      @if (header.crumbs().length) {
        <nav class="crumbs" aria-label="Breadcrumb">
          @for (crumb of header.crumbs(); track $index) {
            @if (crumb.link) {
              <a [routerLink]="crumb.link">{{ crumb.label }}</a>
            } @else {
              <span>{{ crumb.label }}</span>
            }
            <lucide-icon [img]="icons.ChevronRight" [size]="12" />
          }
        </nav>
      }
      <h1>{{ header.title() }}</h1>
    </div>

    <button class="cta btn-secondary" (click)="analyze.emit()">
      <lucide-icon [img]="icons.Plus" [size]="16" [strokeWidth]="2.5" />
      <span>Analyze a stream</span>
    </button>
  `,
  styles: `
    :host {
      position: sticky;
      top: 0;
      z-index: 20;
      display: flex;
      align-items: center;
      gap: 0.75rem;
      height: var(--hc-topbar);
      padding: 0 1.75rem;
      background: rgba(11, 12, 11, 0.8); /* glass: the arena shows through, blurred */
      backdrop-filter: blur(14px) saturate(140%);
      border-bottom: 1px solid var(--hc-border);
    }
    .heading { display: flex; flex-direction: column; justify-content: center; min-width: 0; }
    h1 {
      font-size: 1.0625rem; font-weight: 560;
      white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    }
    .crumbs {
      display: flex; align-items: center; gap: 0.3rem;
      font-size: 0.8125rem; color: var(--hc-text-3); line-height: 1.2;
      lucide-icon:last-child { display: none; }
      a { color: var(--hc-text-3); }
      a:hover { color: var(--hc-text); }
    }
    .cta { margin-left: auto; height: 34px; }
    .menu { display: none; }
    @media (max-width: 900px) {
      :host { padding: 0 1rem; }
      .menu { display: inline-flex; }
    }
    @media (max-width: 520px) {
      .cta span { display: none; }
      .cta { width: 34px; padding: 0; }
    }
  `,
})
export class Topbar {
  protected readonly header = inject(PageHeader);
  protected readonly icons = Icons;
  readonly analyze = output<void>();
  readonly openMenu = output<void>();
}
