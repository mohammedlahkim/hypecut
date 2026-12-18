import { Chart, registerables } from 'chart.js';

/**
 * Chart.js defaults matching the HYPECUT design system. Imported by every chart component,
 * so all charts share fonts, colors, grid and tooltip style.
 */
Chart.register(...registerables);

Chart.defaults.font.family = "'Figtree Variable', 'Figtree', system-ui, sans-serif";
Chart.defaults.font.size = 11;
Chart.defaults.color = '#8f88bf';
Chart.defaults.borderColor = 'rgba(255, 255, 255, 0.06)';
Chart.defaults.plugins.legend.labels.boxWidth = 10;
Chart.defaults.plugins.legend.labels.boxHeight = 10;
Chart.defaults.plugins.legend.labels.usePointStyle = true;
Chart.defaults.plugins.legend.labels.color = '#b8b1df';
Object.assign(Chart.defaults.plugins.tooltip, {
  backgroundColor: '#252055',
  borderColor: 'rgba(255, 255, 255, 0.12)',
  borderWidth: 1,
  titleColor: '#f4f1ff',
  bodyColor: '#b8b1df',
  padding: 10,
  cornerRadius: 8,
  displayColors: true,
  boxPadding: 4,
});

export { Chart };
