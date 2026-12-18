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
    ['--hc-bg', '#14100B'],
    ['--hc-bg-2', '#100D09'],
    ['--hc-card', '#2D2822'],
    ['--hc-elevated', '#38322B'],
    ['--hc-purple', '#FF5B2E'],
    ['--hc-purple-bright', '#FF8A64'],
    ['--hc-cyan', '#8A8378'],
    ['--hc-violet', '#F2A93B'],
    ['--hc-viral', '#FF3B30'],
    ['--hc-text', '#F5EFE8'],
    ['--hc-text-2', '#C4BEB5'],
    ['--hc-text-3', '#A59F95'],
  ];

  protected reroll(): void {
    this.sample.set(Math.round(Math.random() * 5000));
  }
}
