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
    ['--hc-bg', '#09090F'],
    ['--hc-bg-2', '#0E0D17'],
    ['--hc-card', '#13131D'],
    ['--hc-elevated', '#1A1926'],
    ['--hc-purple', '#8B5CF6'],
    ['--hc-purple-bright', '#A78BFA'],
    ['--hc-cyan', '#22D3EE'],
    ['--hc-pink', '#EC4899'],
    ['--hc-viral', '#F43F5E'],
    ['--hc-text', '#F8FAFC'],
    ['--hc-text-2', '#A1A1AA'],
    ['--hc-text-3', '#71717A'],
  ];

  protected reroll(): void {
    this.sample.set(Math.round(Math.random() * 5000));
  }
}
