import { Component, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { RouterOutlet } from '@angular/router';
import { switchMap, timer } from 'rxjs';

import { BackendHealth } from './core/health/backend-health';
import { AnalyzeDialog } from './layout/analyze-dialog';
import { AnalyzeLauncher } from './layout/analyze-launcher';
import { ConfirmDialog } from './shared/feedback/confirm-dialog';
import { Toasts } from './shared/feedback/toasts';
import { Sidebar } from './layout/sidebar';
import { Topbar } from './layout/topbar';

const COLLAPSED_KEY = 'hypecut.sidebar.collapsed';

/** Application shell: sidebar + top bar + the routed page. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Sidebar, Topbar, AnalyzeDialog, ConfirmDialog, Toasts],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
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

  protected openAnalyze(): void {
    this.analyzeDialog().open();
  }
}
