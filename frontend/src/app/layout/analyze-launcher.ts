import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';

/** Lets any page open the shell's "Analyze a stream" dialog (the shell listens to `requests`). */
@Injectable({ providedIn: 'root' })
export class AnalyzeLauncher {
  readonly requests = new Subject<void>();

  open(): void {
    this.requests.next();
  }
}
