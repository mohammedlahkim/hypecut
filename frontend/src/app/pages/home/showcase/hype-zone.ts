import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../../../shared/ui/icons';

/** One player that goes by itself to the hottest stream, drawn with made-up channels. */
@Component({
  selector: 'hc-home-hype-zone',
  imports: [LucideAngularModule, RouterLink],
  templateUrl: './hype-zone.html',
  styleUrl: './hype-zone.scss',
})
export class HomeHypeZone {
  protected readonly icons = Icons;
  protected readonly ranking = [
    { name: 'n3onrush', score: 91, on: true },
    { name: 'kaiplays', score: 64, on: false },
    { name: 'lunaraid', score: 38, on: false },
    { name: 'mrsleepy', score: 12, on: false },
  ];
}
