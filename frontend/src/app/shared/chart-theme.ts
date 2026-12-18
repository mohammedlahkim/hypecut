import { Chart, registerables } from 'chart.js';

/**
 * Chart.js defaults matching the HYPECLUTCH design system. Imported by every chart component,
 * so all charts share fonts, colors, grid and tooltip style.
 */
Chart.register(...registerables);

Chart.defaults.font.family = "'Figtree Variable', 'Figtree', system-ui, sans-serif";
Chart.defaults.font.size = 12;
Chart.defaults.color = '#8d9489';
Chart.defaults.borderColor = 'rgba(214, 224, 208, 0.08)';
Chart.defaults.plugins.legend.labels.boxWidth = 10;
Chart.defaults.plugins.legend.labels.boxHeight = 10;
Chart.defaults.plugins.legend.labels.usePointStyle = true;
Chart.defaults.plugins.legend.labels.color = '#b8beb3';
Object.assign(Chart.defaults.plugins.tooltip, {
  backgroundColor: '#1d211e',
  borderColor: 'rgba(214, 224, 208, 0.3)',
  borderWidth: 1,
  titleColor: '#eef2ea',
  bodyColor: '#b8beb3',
  padding: 10,
  cornerRadius: 6,
  displayColors: true,
  boxPadding: 4,
});

export { Chart };
