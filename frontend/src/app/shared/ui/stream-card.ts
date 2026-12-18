import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { StreamSummary } from '../../core/overview/overview-data';
import { timeAgo } from '../../core/time/time';
import { HypeScore } from './hype-score';
import { PlatformBadge } from './platform-badge';
import { StreamThumb } from './stream-thumb';

/** Clickable stream tile: preview, LIVE state, best hype, platform, highlight count. */
@Component({
  selector: 'hc-stream-card',
  imports: [RouterLink, StreamThumb, HypeScore, PlatformBadge],
  template: `
    @let s = summary();
    <a class="card-interactive" [routerLink]="['/app/streams', s.stream.id]">
      <hc-stream-thumb [stream]="s.stream" [live]="s.watching">
        @if (s.watching) {
          <span class="live-pill"><span class="eq" aria-hidden="true"><i></i><i></i><i></i></span>LIVE</span>
        } @else {
          <span></span>
        }
        @if (s.bestScore !== null) {
          <hc-hype-score [score]="s.bestScore" />
        }
      </hc-stream-thumb>
      <div class="info">
        <div class="row">
          <strong>{{ s.stream.title ?? s.stream.externalId }}</strong>
          <hc-platform-badge [platform]="s.stream.platform" />
        </div>
        <span class="meta">
          @if (s.watching) {
            <span class="watching">Watching the chat</span> ·
          } @else if (s.stream.sourceType === 'VOD') {
            Video ·
          }
          {{ s.highlights.length }} highlight{{ s.highlights.length === 1 ? '' : 's' }} · added {{ ago(s.stream.createdAt) }}
        </span>
      </div>
    </a>
  `,
  styles: `
    :host { display: block; min-width: 0; }
    a {
      display: flex; flex-direction: column; gap: 0.7rem; height: 100%;
      padding: 0.6rem 0.6rem 0.85rem;
      border-radius: var(--hc-radius-lg);
      background: var(--hc-card);
      border: 1px solid var(--hc-border);
      color: var(--hc-text);
    }
    a:hover { color: var(--hc-text); }
    a:hover ::ng-deep img { transform: scale(1.04); }
    .info { display: flex; flex-direction: column; gap: 0.2rem; padding: 0 0.3rem; min-width: 0; }
    .row { justify-content: space-between; gap: 0.5rem; }
    strong { font-size: 0.9375rem; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .meta { font-size: 0.8125rem; color: var(--hc-text-3); }
    .watching { color: var(--hc-success); }
    @media (max-width: 600px) {
      .row { flex-direction: column; align-items: flex-start; gap: 0.3rem; }
    }
  `,
})
export class StreamCard {
  readonly summary = input.required<StreamSummary>();
  protected readonly ago = timeAgo;
}
