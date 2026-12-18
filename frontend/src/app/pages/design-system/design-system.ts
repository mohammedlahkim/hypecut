import { Component, inject, signal } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { ConfirmService } from '../../shared/feedback/confirm.service';
import { ToastService } from '../../shared/feedback/toast.service';
import { CountUp } from '../../shared/ui/count-up';
import { EmptyState } from '../../shared/ui/empty-state';
import { HypeScore } from '../../shared/ui/hype-score';
import { Icons } from '../../shared/ui/icons';
import { PlatformBadge } from '../../shared/ui/platform-badge';
import { StatCard } from '../../shared/ui/stat-card';

/**
 * Living style guide (route /design-system, not in the menu): every design-system piece on one page.
 * Values here are samples to show the components, not backend data.
 */
@Component({
  selector: 'app-design-system',
  imports: [LucideAngularModule, StatCard, EmptyState, HypeScore, PlatformBadge, CountUp],
  templateUrl: './design-system.html',
  styleUrl: './design-system.scss',
})
export class DesignSystem {
  protected readonly icons = Icons;
  protected readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  protected readonly lastAnswer = signal<string>('–');

  protected async demoConfirm(): Promise<void> {
    const ok = await this.confirm.ask({
      title: 'Delete this clip?',
      message: 'Demo only: nothing is deleted.',
      confirmLabel: 'Delete clip',
      danger: true,
    });
    this.lastAnswer.set(ok ? 'confirmed' : 'cancelled');
  }
  protected readonly sample = signal(1280);
  protected readonly colors = [
    ['--hc-bg', '#0B0C0B'],
    ['--hc-bg-2', '#080908'],
    ['--hc-card', '#151816'],
    ['--hc-elevated', '#1D211E'],
    ['--hc-purple', '#7FBF00'],
    ['--hc-purple-bright', '#C8FF5A'],
    ['--hc-cyan', '#9AA39A'],
    ['--hc-lime', '#B4FF1F'],
    ['--hc-viral', '#FF3D33'],
    ['--hc-text', '#EEF2EA'],
    ['--hc-text-2', '#B8BEB3'],
    ['--hc-text-3', '#8D9489'],
  ];

  protected reroll(): void {
    this.sample.set(Math.round(Math.random() * 5000));
  }
}
