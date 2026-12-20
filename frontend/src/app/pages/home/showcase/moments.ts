import { Component } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../../../shared/ui/icons';

/** What the detector counts and what it ignores, shown on a made-up chat; then the thumbs that tune it. */
@Component({
  selector: 'hc-home-moments',
  imports: [LucideAngularModule],
  templateUrl: './moments.html',
  styleUrl: './moments.scss',
})
export class HomeMoments {
  protected readonly icons = Icons;
  protected readonly chat = [
    { who: 'zeyna', text: 'KEKW KEKW KEKW', tag: 'Reaction', kind: 'up' },
    { who: 'mitch_ttv', text: 'CLIP IT 😭', tag: 'Asks for a clip', kind: 'up' },
    { who: 'lou', text: 'no way he hit that', tag: 'Counted', kind: 'plain' },
    { who: 'spam_bot', text: 'buy followers cheap ×12', tag: 'Counted once', kind: 'down' },
    { who: 'raid', text: '400 viewers raiding from bigstreamer', tag: 'Paused 60 s', kind: 'down' },
  ];
}
