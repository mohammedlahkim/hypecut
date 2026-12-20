import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../../../shared/ui/icons';

/** The 9:16 version of a clip, drawn as a phone, then the two places it can be posted. */
@Component({
  selector: 'hc-home-vertical',
  imports: [LucideAngularModule, RouterLink],
  templateUrl: './vertical.html',
  styleUrl: './vertical.scss',
})
export class HomeVertical {
  protected readonly icons = Icons;
}
