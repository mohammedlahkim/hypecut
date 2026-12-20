import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ServerFeatures } from '../../core/server-features';
import { LEGAL } from './legal-details';

/** /privacy and /terms: the route says which one. Short and in plain words. */
@Component({
  selector: 'hc-legal',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './legal.html',
  styleUrl: './legal.scss',
})
export class Legal {
  readonly page = input<'privacy' | 'terms'>('privacy');
  protected readonly legal = LEGAL;
  protected readonly operator = LEGAL.operator || '[name to fill in before going live]';
  protected readonly email = LEGAL.email || '[email to fill in before going live]';
  protected readonly features = inject(ServerFeatures);
}
