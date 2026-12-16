import { Routes } from '@angular/router';

import { HeaderData } from './layout/page-header';

/** data.header = what the top bar shows (title + breadcrumbs). */
const header = (title: string, crumbs?: HeaderData['crumbs']) => ({ header: { title, crumbs } satisfies HeaderData });

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/overview/overview').then((m) => m.Overview),
    title: 'HYPECUT',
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
    data: header('Stream', [{ label: 'Streams', link: '/streams' }]),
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
    data: header('Design system', [{ label: 'Settings', link: '/settings' }]),
  },
  { path: '**', redirectTo: '' },
];
