import { Chart, registerables } from 'chart.js';

/**
 * Chart.js defaults matching the HYPECUT design system. Imported by every chart component,
 * so all charts share fonts, colors, grid and tooltip style.
 */
Chart.register(...registerables);

Chart.defaults.font.family = "'Inter Variable', 'Inter', system-ui, sans-serif";
Chart.defaults.font.size = 11;
Chart.defaults.color = '#85858f';
Chart.defaults.borderColor = 'rgba(255, 255, 255, 0.06)';
Chart.defaults.plugins.legend.labels.boxWidth = 10;
Chart.defaults.plugins.legend.labels.boxHeight = 10;
Chart.defaults.plugins.legend.labels.usePointStyle = true;
Chart.defaults.plugins.legend.labels.color = '#a1a1aa';
Object.assign(Chart.defaults.plugins.tooltip, {
  backgroundColor: '#1a1926',
  borderColor: 'rgba(255, 255, 255, 0.12)',
  borderWidth: 1,
  titleColor: '#f8fafc',
  bodyColor: '#a1a1aa',
  padding: 10,
  cornerRadius: 8,
  displayColors: true,
  boxPadding: 4,
});

export { Chart };
