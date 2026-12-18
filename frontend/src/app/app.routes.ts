import { Routes } from '@angular/router';

import { HeaderData } from './layout/page-header';

/** data.header = what the top bar shows (title + breadcrumbs). */
const header = (title: string, crumbs?: HeaderData['crumbs']) => ({ header: { title, crumbs } satisfies HeaderData });

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./pages/home/home').then((m) => m.Home),
    title: 'HYPECUT · Find the moments your chat explodes',
  },
  {
    path: 'app',
    loadComponent: () => import('./layout/app-shell').then((m) => m.AppShell),
    children: [
      {
        path: '',
        loadComponent: () => import('./pages/overview/overview').then((m) => m.Overview),
        title: 'HYPECUT · Overview',
        data: header('Overview'),
      },
      {
        path: 'streams',
        loadComponent: () => import('./pages/streams/streams').then((m) => m.Streams),
        title: 'HYPECUT · Streams',
        data: header('Streams'),
      },
      {
        path: 'streams/:id',
        loadComponent: () => import('./pages/stream-dashboard/stream-dashboard').then((m) => m.StreamDashboard),
        title: 'HYPECUT · Stream',
        data: header('Stream', [{ label: 'Streams', link: '/app/streams' }]),
      },
      {
        path: 'wall',
        loadComponent: () => import('./pages/wall/wall').then((m) => m.Wall),
        title: 'HYPECUT · Wall',
        data: header('Wall'),
      },
      {
        path: 'clips',
        loadComponent: () => import('./pages/clips/clips').then((m) => m.Clips),
        title: 'HYPECUT · Clips',
        data: header('Clips'),
      },
      {
        path: 'settings',
        loadComponent: () => import('./pages/settings/settings').then((m) => m.Settings),
        title: 'HYPECUT · Settings',
        data: header('Settings'),
      },
      {
        path: 'design-system',
        loadComponent: () => import('./pages/design-system/design-system').then((m) => m.DesignSystem),
        title: 'HYPECUT · Design system',
        data: header('Design system', [{ label: 'Settings', link: '/app/settings' }]),
      },
    ],
  },
  // Addresses from before the dashboard moved under /app keep working.
  { path: 'streams', redirectTo: 'app/streams' },
  { path: 'streams/:id', redirectTo: 'app/streams/:id' },
  { path: 'clips', redirectTo: 'app/clips' },
  { path: 'wall', redirectTo: 'app/wall' },
  { path: 'settings', redirectTo: 'app/settings' },
  { path: 'design-system', redirectTo: 'app/design-system' },
  { path: '**', redirectTo: '' },
];
