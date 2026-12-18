import { ParticleField } from '../shared/fx/particle-field';
import { Component, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';
import { switchMap, timer } from 'rxjs';

import { BackendHealth } from '../core/health/backend-health';
import { AnalyzeDialog } from './analyze-dialog';
import { AnalyzeLauncher } from './analyze-launcher';
import { Sidebar } from './sidebar';
import { Topbar } from './topbar';

const COLLAPSED_KEY = 'hypecut.sidebar.collapsed';

/** Dashboard layout: sidebar + top bar + the routed dashboard page. Lives at /app. */
@Component({
  selector: 'hc-app-shell',
  imports: [RouterOutlet, Sidebar, Topbar, AnalyzeDialog, ParticleField],
  templateUrl: './app-shell.html',
  styleUrl: './app-shell.scss',
})
export class AppShell {
  private readonly health = inject(BackendHealth);
  private readonly analyzeDialog = viewChild.required(AnalyzeDialog);

  /** Asked now, then every 15 s: the sidebar shows when the backend goes down or comes back. */
  protected readonly backendStatus = toSignal(timer(0, 15_000).pipe(switchMap(() => this.health.status())));
  protected readonly collapsed = signal(localStorage.getItem(COLLAPSED_KEY) === 'true');
  protected readonly mobileMenu = signal(false);

  constructor() {
    inject(AnalyzeLauncher).requests.pipe(takeUntilDestroyed()).subscribe(() => this.openAnalyze());
  }

  protected toggleCollapse(): void {
    this.collapsed.update((c) => !c);
    localStorage.setItem(COLLAPSED_KEY, String(this.collapsed()));
  }

  /** A bare "#main-content" resolves against <base href="/"> and would open the homepage: focus the content here. */
  protected skipToContent(event: Event): void {
    event.preventDefault();
    document.getElementById('main-content')?.focus();
  }

  protected openAnalyze(): void {
    this.analyzeDialog().open();
  }
}
