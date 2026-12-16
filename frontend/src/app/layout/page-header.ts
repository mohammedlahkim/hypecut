import { Injectable, inject, signal } from '@angular/core';
import { ActivatedRouteSnapshot, NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';

export interface Crumb {
  label: string;
  link?: string;
}

/** Route data read by the shell: <code>data: { header: { title: 'Clips', crumbs: [...] } }</code>. */
export interface HeaderData {
  title: string;
  crumbs?: Crumb[];
}

/**
 * Title + breadcrumbs shown in the top bar.
 * Set from the route's data on every navigation; a page can refine it once its data is loaded
 * (e.g. the stream dashboard replaces "Stream" by the channel name).
 */
@Injectable({ providedIn: 'root' })
export class PageHeader {
  readonly title = signal('');
  readonly crumbs = signal<Crumb[]>([]);

  constructor() {
    const router = inject(Router);
    router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => {
      const data = deepest(router.routerState.snapshot.root).data['header'] as HeaderData | undefined;
      this.title.set(data?.title ?? '');
      this.crumbs.set(data?.crumbs ?? []);
    });
  }

  set(title: string, crumbs?: Crumb[]): void {
    this.title.set(title);
    if (crumbs) {
      this.crumbs.set(crumbs);
    }
  }
}

function deepest(route: ActivatedRouteSnapshot): ActivatedRouteSnapshot {
  return route.firstChild ? deepest(route.firstChild) : route;
}
