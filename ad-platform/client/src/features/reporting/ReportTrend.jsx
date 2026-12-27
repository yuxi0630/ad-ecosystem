import { useId, useState } from 'react';
import { dailyReports, money, number, rate } from './reporting.js';

const labels = { impressions: '曝光量', clicks: '点击量', ctr: '点击率', spend: '消耗金额', revenue: '媒体收益' };

export default function ReportTrend({ rows, range, publisher }) {
  const [metric, setMetric] = useState('impressions');
  const [hovered, setHovered] = useState(null);
  const gradient = useId();
  const days = dailyReports(rows, range.from, range.to);
  const values = days.map(day => metric === 'ctr' ? Number(day.impressions) ? 100 * day.clicks / day.impressions : 0 : Number(day[metric]));
  const max = Math.max(0, ...values) || 1;
  const width = 960, left = 88, right = 24, top = 28, bottom = 196;
  const x = index => days.length === 1 ? (left + width - right) / 2 : left + index * (width - left - right) / (days.length - 1);
  const y = value => bottom - value / max * (bottom - top);
  const points = values.map((value, index) => `${x(index)},${y(value)}`).join(' ');
  const moneyMetric = ['spend', 'revenue'].includes(metric);
  const format = (value, day) => metric === 'ctr' ? rate(day) : moneyMetric ? money(value) : number(value);
  const tick = value => metric === 'ctr' ? value.toFixed(1) + '%' : (moneyMetric ? '¥' : '') + value.toLocaleString('zh-CN', { notation: 'compact', maximumFractionDigits: moneyMetric && value > 0 && value < .01 ? 7 : 1 });
  const active = hovered == null ? null : Math.min(hovered, days.length - 1);
  return <section className="report-panel report-trend" aria-labelledby="trend-title">
    <div className="report-panel-heading"><h2 id="trend-title">投放趋势</h2><div className="report-segmented" aria-label="趋势指标">
      {['impressions', 'clicks', 'ctr', publisher ? 'revenue' : 'spend'].map(key => <button key={key} type="button" aria-pressed={metric === key}
        onClick={() => { setMetric(key); setHovered(null); }}>{labels[key]}</button>)}
    </div></div>
    {!rows.length ? <p className="report-empty">当前条件下暂无投放数据</p> : <div className="report-chart">
      <svg viewBox={`0 0 ${width} 240`} role="img" tabIndex={0} aria-label={`每日${labels[metric]}趋势，可用左右方向键查看每日数据`}
        onMouseLeave={() => setHovered(null)} onKeyDown={event => {
          if (!['ArrowLeft', 'ArrowRight', 'Escape'].includes(event.key)) return;
          event.preventDefault();
          setHovered(event.key === 'Escape' ? null : Math.max(0, Math.min(days.length - 1, (active ?? days.length - 1) + (event.key === 'ArrowLeft' ? -1 : 1))));
        }}>
        <title>{range.from} 至 {range.to}，每日{labels[metric]}；完整数值可在按日期明细中查看。</title>
        <defs><linearGradient id={gradient} x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="#4277cb" stopOpacity=".18" /><stop offset="100%" stopColor="#4277cb" stopOpacity=".015" /></linearGradient></defs>
        {[0, .25, .5, .75, 1].map(step => <g key={step}><line x1={left} x2={width - right} y1={y(max * step)} y2={y(max * step)} stroke="#e9edf4" strokeDasharray={step ? '3 4' : undefined} />
          <text x={left - 14} y={y(max * step) + 4} textAnchor="end">{tick(max * step)}</text></g>)}
        <polygon points={`${x(0)},${bottom} ${points} ${x(days.length - 1)},${bottom}`} fill={`url(#${gradient})`} />
        <polyline points={points} fill="none" stroke="#3970c4" strokeWidth="2.4" strokeLinejoin="round" strokeLinecap="round" />
        {days.length === 1 && <circle cx={x(0)} cy={y(values[0])} r="4" fill="#3970c4" />}
        {[...new Set([0, Math.floor((days.length - 1) / 2), days.length - 1])].map(index => <text key={index} x={x(index)} y="225" textAnchor={index === 0 ? 'start' : index === days.length - 1 ? 'end' : 'middle'}>{days[index].date.slice(5).replace('-', '/')}</text>)}
        {days.map((day, index) => <rect key={day.date} x={index ? (x(index - 1) + x(index)) / 2 : left - 8} y={top}
          width={days.length === 1 ? width - left - right : (width - left - right) / (days.length - 1)} height={bottom - top} fill="transparent" onMouseEnter={() => setHovered(index)}>
          <title>{day.date} · {labels[metric]} {format(values[index], day)}</title></rect>)}
        {active != null && <g pointerEvents="none"><line x1={x(active)} x2={x(active)} y1={top} y2={bottom} stroke="#9eb9de" strokeDasharray="4 3" />
          <circle cx={x(active)} cy={y(values[active])} r="4" fill="#fff" stroke="#3970c4" strokeWidth="2" />
          <g transform={`translate(${Math.max(left, Math.min(width - 220, x(active) - 100))}, 3)`}><rect width="196" height="49" rx="6" fill="#203854" />
            <text x="12" y="18" fill="#c8d7eb">{days[active].date}</text><text x="12" y="37" fill="#fff">{labels[metric]} {format(values[active], days[active])}</text></g>
        </g>}
      </svg>
    </div>}
  </section>;
}
