import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Public homepage. Placeholder until the real page is built. */
@Component({
  selector: 'hc-home',
  imports: [RouterLink],
  template: `<main><h1>HYPECUT</h1><a routerLink="/app">Open the dashboard</a></main>`,
})
export class Home {}
