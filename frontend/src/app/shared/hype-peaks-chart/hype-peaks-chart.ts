import { Component, ElementRef, OnDestroy, afterNextRender, effect, input, viewChild } from '@angular/core';
import type { ChartConfiguration } from 'chart.js';

import { HYPE_LEVEL_COLOR, hypeLevel } from '../../core/hype/hype-level';
import { Chart } from '../chart-theme';

export interface DayActivity {
  /** Local day, e.g. "Dec 16". */
  label: string;
  highlights: number;
  /** Best hype score of the day, null when there was no highlight. */
  best: number | null;
}

/**
 * Hype activity over the last days: bars = highlights per day (purple → cyan gradient),
 * dots = the best score of each day, colored by hype level.
 */
@Component({
  selector: 'hc-hype-peaks-chart',
  template: '<canvas #canvas></canvas>',
  styles: ':host { display: block; position: relative; height: 240px; }',
})
export class HypePeaksChart implements OnDestroy {
  readonly days = input.required<DayActivity[]>();

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart;

  constructor() {
    afterNextRender(() => {
      const ctx = this.canvas().nativeElement.getContext('2d')!;
      const gradient = ctx.createLinearGradient(0, 240, 0, 0);
      gradient.addColorStop(0, 'rgba(139, 92, 246, 0.25)');
      gradient.addColorStop(1, 'rgba(34, 211, 238, 0.85)');

      const config: ChartConfiguration<'bar' | 'line'> = {
        type: 'bar',
        data: {
          labels: [],
          datasets: [
            {
              type: 'bar',
              label: 'Highlights',
              data: [],
              yAxisID: 'count',
              backgroundColor: gradient,
              hoverBackgroundColor: '#22d3ee',
              borderRadius: 5,
              borderSkipped: false,
              maxBarThickness: 26,
              order: 2,
            },
            {
              type: 'line',
              label: 'Best hype',
              data: [],
              yAxisID: 'score',
              borderColor: 'rgba(236, 72, 153, 0.55)',
              borderWidth: 1.5,
              borderDash: [4, 4],
              pointRadius: 5,
              pointHoverRadius: 7,
              pointBorderWidth: 2,
              pointBorderColor: '#13131d',
              spanGaps: true,
              tension: 0.35,
              order: 1,
            },
          ],
        },
        options: {
          maintainAspectRatio: false,
          animation: { duration: matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 700 },
          interaction: { mode: 'index', intersect: false },
          scales: {
            x: { grid: { display: false } },
            count: { position: 'left', beginAtZero: true, ticks: { precision: 0 }, grid: { color: 'rgba(255,255,255,0.05)' } },
            score: { position: 'right', min: 0, max: 100, grid: { drawOnChartArea: false }, ticks: { stepSize: 25 } },
          },
          plugins: { legend: { position: 'top', align: 'end' } },
        },
      };
      this.chart = new Chart(ctx, config as ChartConfiguration);
      this.render(this.days());
    });
    effect(() => this.render(this.days()));
  }

  ngOnDestroy(): void {
    this.chart?.destroy();
  }

  private render(days: DayActivity[]): void {
    if (!this.chart) {
      return;
    }
    const [bars, line] = this.chart.data.datasets;
    this.chart.data.labels = days.map((d) => d.label);
    bars.data = days.map((d) => d.highlights);
    line.data = days.map((d) => d.best);
    (line as { pointBackgroundColor?: string[] }).pointBackgroundColor = days.map((d) =>
      d.best === null ? 'transparent' : HYPE_LEVEL_COLOR[hypeLevel(d.best)],
    );
    this.chart.update();
  }
}
