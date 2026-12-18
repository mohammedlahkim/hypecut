import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

import { ConfirmDialog } from './shared/feedback/confirm-dialog';
import { Toasts } from './shared/feedback/toasts';

/** Root: the routed page (homepage or the /app dashboard) plus the dialogs and toasts every page can use. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ConfirmDialog, Toasts],
  template: `
    <router-outlet />
    <hc-confirm-dialog />
    <hc-toasts />
  `,
})
export class App {}
