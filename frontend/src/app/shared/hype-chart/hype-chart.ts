import { Component, ElementRef, OnDestroy, afterNextRender, effect, input, viewChild } from '@angular/core';
import { Chart, registerables } from 'chart.js';

import { HypeResult } from '../../core/api/models';

Chart.register(...registerables);

const HYPE_COLOR = '#ff4d8d';
const MESSAGES_COLOR = '#7c8cff';
const HIGHLIGHT_COLOR = '#ffd23f';

/**
 * Live line chart: hype score (0-100, left axis) and messages per window (right axis).
 * Highlight moments are drawn as big yellow points.
 * Chart.js draws on a <canvas>; this component only feeds it the latest points.
 */
@Component({
  selector: 'app-hype-chart',
  template: '<canvas #canvas></canvas>',
  styles: ':host { display: block; position: relative; height: 300px; }',
})
export class HypeChart implements OnDestroy {
  readonly points = input.required<HypeResult[]>();

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart<'line'>;

  constructor() {
    // The canvas only exists once the component is in the page.
    afterNextRender(() => {
      this.chart = new Chart(this.canvas().nativeElement, {
        type: 'line',
        data: {
          labels: [],
          datasets: [
            {
              label: 'Hype score',
              data: [],
              yAxisID: 'score',
              borderColor: HYPE_COLOR,
              backgroundColor: 'rgba(255, 77, 141, 0.15)',
              fill: true,
              tension: 0.3,
            },
            {
              label: 'Messages / 5 s',
              data: [],
              yAxisID: 'messages',
              borderColor: MESSAGES_COLOR,
              borderDash: [4, 4],
              pointRadius: 0,
              tension: 0.3,
            },
          ],
        },
        options: {
          animation: false,
          maintainAspectRatio: false,
          interaction: { mode: 'index', intersect: false },
          scales: {
            score: { position: 'left', min: 0, max: 100, title: { display: true, text: 'Hype' } },
            messages: { position: 'right', beginAtZero: true, grid: { drawOnChartArea: false } },
          },
          plugins: { legend: { labels: { color: '#ccc' } } },
        },
      });
      this.render(this.points());
    });

    // Every time new points arrive, redraw.
    effect(() => this.render(this.points()));
  }

  ngOnDestroy(): void {
    this.chart?.destroy();
  }

  private render(points: HypeResult[]): void {
    if (!this.chart) {
      return; // not drawn yet: afterNextRender will call us
    }
    const [hype, messages] = this.chart.data.datasets;
    this.chart.data.labels = points.map((p) => new Date(p.at).toLocaleTimeString());
    hype.data = points.map((p) => p.score);
    messages.data = points.map((p) => p.messages);
    // Per-point styling: highlights stand out.
    hype.pointRadius = points.map((p) => (p.highlight ? 7 : 2));
    hype.pointBackgroundColor = points.map((p) => (p.highlight ? HIGHLIGHT_COLOR : HYPE_COLOR));
    this.chart.update();
  }
}
