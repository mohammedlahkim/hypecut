import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./pages/home/home').then((m) => m.Home), title: 'HYPECUT' },
  {
    path: 'streams/:id',
    loadComponent: () => import('./pages/stream-dashboard/stream-dashboard').then((m) => m.StreamDashboard),
    title: 'HYPECUT · Dashboard',
  },
  { path: 'clips', loadComponent: () => import('./pages/clips/clips').then((m) => m.Clips), title: 'HYPECUT · Clips' },
  {
    path: 'settings',
    loadComponent: () => import('./pages/settings/settings').then((m) => m.Settings),
    title: 'HYPECUT · Settings',
  },
  { path: '**', redirectTo: '' },
];
