import { Routes } from '@angular/router';

import { HeaderData } from './layout/page-header';
import { authGuard, guestGuard } from './core/auth/auth.guard';

/** data.header = what the top bar shows (title + breadcrumbs). */
const header = (title: string, crumbs?: HeaderData['crumbs']) => ({ header: { title, crumbs } satisfies HeaderData });

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./pages/home/home').then((m) => m.Home),
    title: 'HYPECLUTCH · Find the moments your chat explodes',
  },
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./pages/auth/auth-page').then((m) => m.AuthPage),
    title: 'HYPECLUTCH · Log in',
    data: { mode: 'login' },
  },
  {
    path: 'signup',
    canActivate: [guestGuard],
    loadComponent: () => import('./pages/auth/auth-page').then((m) => m.AuthPage),
    title: 'HYPECLUTCH · Create your account',
    data: { mode: 'signup' },
  },
  {
    path: 'forgot-password',
    loadComponent: () => import('./pages/auth/password-page').then((m) => m.PasswordPage),
    title: 'HYPECLUTCH · Forgot password',
    data: { step: 'forgot' },
  },
  {
    path: 'reset-password',
    loadComponent: () => import('./pages/auth/password-page').then((m) => m.PasswordPage),
    title: 'HYPECLUTCH · New password',
    data: { step: 'reset' },
  },
  {
    path: 'privacy',
    loadComponent: () => import('./pages/legal/legal').then((m) => m.Legal),
    title: 'HYPECLUTCH · Privacy policy',
    data: { page: 'privacy' },
  },
  {
    path: 'terms',
    loadComponent: () => import('./pages/legal/legal').then((m) => m.Legal),
    title: 'HYPECLUTCH · Terms of use',
    data: { page: 'terms' },
  },
  {
    path: 'pricing',
    loadComponent: () => import('./pages/pricing/pricing').then((m) => m.Pricing),
    title: 'HYPECLUTCH · Pricing',
  },
  {
    path: 'app',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/app-shell').then((m) => m.AppShell),
    children: [
      {
        path: '',
        loadComponent: () => import('./pages/overview/overview').then((m) => m.Overview),
        title: 'HYPECLUTCH · Overview',
        data: header('Overview'),
      },
      {
        path: 'streams',
        loadComponent: () => import('./pages/streams/streams').then((m) => m.Streams),
        title: 'HYPECLUTCH · Streams',
        data: header('Streams'),
      },
      {
        path: 'streams/:id',
        loadComponent: () => import('./pages/stream-dashboard/stream-dashboard').then((m) => m.StreamDashboard),
        title: 'HYPECLUTCH · Stream',
        data: header('Stream', [{ label: 'Streams', link: '/app/streams' }]),
      },
      {
        path: 'wall',
        loadComponent: () => import('./pages/wall/wall').then((m) => m.Wall),
        title: 'HYPECLUTCH · Wall',
        data: header('Wall'),
      },
      {
        path: 'hype-zone',
        loadComponent: () => import('./pages/hype-zone/hype-zone').then((m) => m.HypeZone),
        title: 'HYPECLUTCH · Hype Zone',
        data: header('Hype Zone'),
      },
      {
        path: 'clips',
        loadComponent: () => import('./pages/clips/clips').then((m) => m.Clips),
        title: 'HYPECLUTCH · Clips',
        data: header('Clips'),
      },
      {
        path: 'clips/:id/vertical',
        loadComponent: () => import('./pages/vertical/vertical-editor').then((m) => m.VerticalEditor),
        title: 'HYPECLUTCH · Vertical clip',
        data: header('Vertical clip', [{ label: 'Clips', link: '/app/clips' }]),
      },
      {
        path: 'settings',
        loadComponent: () => import('./pages/settings/settings').then((m) => m.Settings),
        title: 'HYPECLUTCH · Settings',
        data: header('Settings'),
      },
      {
        path: 'design-system',
        loadComponent: () => import('./pages/design-system/design-system').then((m) => m.DesignSystem),
        title: 'HYPECLUTCH · Design system',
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
