import { Component, input, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { BackendStatus } from '../core/health/backend-health';
import { Icons } from '../shared/ui/icons';

/** Left navigation. Collapsed = icons only (desktop). On mobile it slides in as a drawer. */
@Component({
  selector: 'hc-sidebar',
  imports: [RouterLink, RouterLinkActive, LucideAngularModule],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
  host: { '[class.collapsed]': 'collapsed()' },
})
export class Sidebar {
  readonly collapsed = input(false);
  readonly backendStatus = input<BackendStatus | undefined>();
  readonly toggleCollapse = output<void>();
  /** Emitted when a link is clicked (closes the mobile drawer). */
  readonly navigate = output<void>();

  protected readonly icons = Icons;
  protected readonly nav = [
    { label: 'Overview', link: '/app', icon: Icons.LayoutDashboard, exact: true },
    { label: 'Streams', link: '/app/streams', icon: Icons.Radio, exact: false },
    { label: 'Wall', link: '/app/wall', icon: Icons.LayoutGrid, exact: false },
    { label: 'Clips', link: '/app/clips', icon: Icons.Clapperboard, exact: false },
    { label: 'Settings', link: '/app/settings', icon: Icons.Settings, exact: false },
  ];
}
