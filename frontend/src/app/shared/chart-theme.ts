import { Chart, registerables } from 'chart.js';

/**
 * Chart.js defaults matching the HYPECUT design system. Imported by every chart component,
 * so all charts share fonts, colors, grid and tooltip style.
 */
Chart.register(...registerables);

Chart.defaults.font.family = "'Figtree Variable', 'Figtree', system-ui, sans-serif";
Chart.defaults.font.size = 12;
Chart.defaults.color = '#a59f95';
Chart.defaults.borderColor = 'rgba(245, 239, 232, 0.07)';
Chart.defaults.plugins.legend.labels.boxWidth = 10;
Chart.defaults.plugins.legend.labels.boxHeight = 10;
Chart.defaults.plugins.legend.labels.usePointStyle = true;
Chart.defaults.plugins.legend.labels.color = '#c4beb5';
Object.assign(Chart.defaults.plugins.tooltip, {
  backgroundColor: '#38322b',
  borderColor: 'rgba(245, 239, 232, 0.16)',
  borderWidth: 1,
  titleColor: '#f5efe8',
  bodyColor: '#c4beb5',
  padding: 10,
  cornerRadius: 6,
  displayColors: true,
  boxPadding: 4,
});

export { Chart };
