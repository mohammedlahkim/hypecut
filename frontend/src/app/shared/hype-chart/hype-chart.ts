import { Component, ElementRef, OnDestroy, afterNextRender, effect, input, viewChild } from '@angular/core';
import { Chart } from '../chart-theme';

import { HypeResult } from '../../core/api/models';
import { HYPE_LEVEL_COLOR, hypeLevel } from '../../core/hype/hype-level';

const HYPE_COLOR = '#b98cff';
const MESSAGES_COLOR = '#22e1ff';

/**
 * Live line chart: hype score (0-100, left axis) and messages per window (right axis).
 * Highlight moments are drawn as big points in the color of their hype level.
 * Chart.js draws on a <canvas>; this component only feeds it the latest points.
 */
@Component({
  selector: 'app-hype-chart',
  template: '<canvas #canvas></canvas>',
  styles: ':host { display: block; position: relative; height: 280px; }',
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
              borderWidth: 2,
              // soft purple glow under the curve, fading to nothing at the bottom
              backgroundColor: (ctx) => {
                const area = ctx.chart.chartArea;
                if (!area) return 'rgba(155, 92, 255, 0.14)';
                const g = ctx.chart.ctx.createLinearGradient(0, area.top, 0, area.bottom);
                g.addColorStop(0, 'rgba(155, 92, 255, 0.38)');
                g.addColorStop(1, 'rgba(155, 92, 255, 0)');
                return g;
              },
              fill: true,
              tension: 0.35,
              pointBorderColor: '#141024',
            },
            {
              label: 'Messages / 5 s',
              data: [],
              yAxisID: 'messages',
              borderColor: 'rgba(196, 190, 181, 0.55)',
              borderWidth: 1.5,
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
            x: { grid: { display: false }, ticks: { maxTicksLimit: 8, maxRotation: 0 } },
            score: { position: 'left', min: 0, max: 100, ticks: { stepSize: 25 }, grid: { color: 'rgba(245,239,232,0.06)' } },
            messages: { position: 'right', beginAtZero: true, suggestedMax: 10, grid: { drawOnChartArea: false }, ticks: { color: MESSAGES_COLOR } },
          },
          plugins: { legend: { position: 'top', align: 'end' } },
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
    hype.pointRadius = points.map((p) => (p.highlight ? 7 : 0));
    hype.pointHoverRadius = points.map((p) => (p.highlight ? 9 : 4));
    hype.pointBorderWidth = points.map((p) => (p.highlight ? 2 : 0));
    hype.pointBackgroundColor = points.map((p) => (p.highlight ? HYPE_LEVEL_COLOR[hypeLevel(p.score)] : HYPE_COLOR));
    this.chart.update();
  }
}
