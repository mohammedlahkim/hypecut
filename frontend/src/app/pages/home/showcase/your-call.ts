import { Component } from '@angular/core';
import { LucideAngularModule } from 'lucide-angular';

import { Icons } from '../../../shared/ui/icons';

/** The Clip now button, and what HYPECLUTCH does by itself when chat explodes. */
@Component({
  selector: 'hc-home-your-call',
  imports: [LucideAngularModule],
  templateUrl: './your-call.html',
  styleUrl: './your-call.scss',
})
export class HomeYourCall {
  protected readonly icons = Icons;
  protected readonly choices = [
    { title: 'Make the video', text: 'Every moment becomes a vertical clip, captions included.', on: true },
    { title: 'Only the big ones', text: 'Just the moments that score 75 or more.', on: false },
    { title: 'Save, pick later', text: 'The clips wait in “To pick”: you choose what to keep.', on: false },
    { title: 'Don’t clip', text: 'Moments are listed, nothing is recorded.', on: false },
  ];
}
