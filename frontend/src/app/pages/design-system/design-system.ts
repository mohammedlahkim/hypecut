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
    ['--hc-bg', '#07050D'],
    ['--hc-bg-2', '#0B0814'],
    ['--hc-card', '#141024'],
    ['--hc-elevated', '#1C1631'],
    ['--hc-purple', '#7436FF'],
    ['--hc-purple-bright', '#B98CFF'],
    ['--hc-cyan', '#22E1FF'],
    ['--hc-lime', '#C6FF3D'],
    ['--hc-viral', '#FF3B5C'],
    ['--hc-text', '#F2EFFF'],
    ['--hc-text-2', '#C3BCE0'],
    ['--hc-text-3', '#9A92BD'],
  ];

  protected reroll(): void {
    this.sample.set(Math.round(Math.random() * 5000));
  }
}
