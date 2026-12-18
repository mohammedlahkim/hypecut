import { Chart, registerables } from 'chart.js';

/**
 * Chart.js defaults matching the HYPECUT design system. Imported by every chart component,
 * so all charts share fonts, colors, grid and tooltip style.
 */
Chart.register(...registerables);

Chart.defaults.font.family = "'Figtree Variable', 'Figtree', system-ui, sans-serif";
Chart.defaults.font.size = 12;
Chart.defaults.color = '#9a92bd';
Chart.defaults.borderColor = 'rgba(185, 140, 255, 0.08)';
Chart.defaults.plugins.legend.labels.boxWidth = 10;
Chart.defaults.plugins.legend.labels.boxHeight = 10;
Chart.defaults.plugins.legend.labels.usePointStyle = true;
Chart.defaults.plugins.legend.labels.color = '#c3bce0';
Object.assign(Chart.defaults.plugins.tooltip, {
  backgroundColor: '#1c1631',
  borderColor: 'rgba(185, 140, 255, 0.3)',
  borderWidth: 1,
  titleColor: '#f2efff',
  bodyColor: '#c3bce0',
  padding: 10,
  cornerRadius: 6,
  displayColors: true,
  boxPadding: 4,
});

export { Chart };
