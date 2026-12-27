import { Children } from 'react';
import DateField from '../../components/DateField.jsx';
import Icon from '../../components/Icon.jsx';
import { reportRange } from './reporting.js';

export function ReportHeader({ title, loading, refresh }) {
  return <div className="report-heading"><h1>{title}</h1>
    <button className="secondary report-refresh" disabled={loading} onClick={refresh}><Icon name="refresh" size={15} />刷新</button></div>;
}

export function ReportFilters({ draft, setDraft, apply, loading, label = '报表筛选', children }) {
  return <section className="report-panel report-filter-panel" aria-label={label}>
    <form onSubmit={event => { event.preventDefault(); apply(draft); }}>
      <div className="report-period-row"><div className="report-period-fields">
        <span>日期范围</span><label><span className="report-sr-only">开始日期</span><DateField required value={draft.from} onChange={event => setDraft(previous => ({ ...previous, from: event.target.value }))} /></label>
        <span className="report-period-separator">至</span><label><span className="report-sr-only">结束日期</span><DateField required value={draft.to} onChange={event => setDraft(previous => ({ ...previous, to: event.target.value }))} /></label>
      </div><div className="report-quick-dates" aria-label="快捷日期">{[[1, '今天'], [7, '近 7 天'], [30, '近 30 天']].map(([days, text]) => {
        const range = reportRange(days), selected = draft.from === range.from && draft.to === range.to;
        return <button key={days} type="button" aria-pressed={selected} disabled={loading} onClick={() => apply({ ...draft, ...range })}>{text}</button>;
      })}</div><div className="report-query-actions"><button disabled={loading}>查询</button>
        <button type="button" className="secondary" disabled={loading} onClick={() => apply(reportRange())}>重置</button></div></div>
      {Children.toArray(children).length > 0 && <div className="report-filter-fields">{children}</div>}
    </form>
  </section>;
}

export function FilterSelect({ label, value = '', onChange, options = [], placeholder = '全部', disabled = false }) {
  return <label className="report-filter-select">{label}<select aria-label={label} value={value} onChange={event => onChange(event.target.value)} disabled={disabled}>
    <option value="">{placeholder}</option>{options.map(option => <option key={option.id} value={option.id}>{option.title}</option>)}
  </select></label>;
}

export function ReportMetrics({ metrics, unavailable = false }) {
  return <section className="report-metrics" aria-label="统计指标" style={{ '--metric-count': metrics.length }}>{metrics.map(([title, value, hint]) => <div key={title} title={`${title}：${value}${hint ? ' · ' + hint : ''}`}>
    <span>{title}</span><strong>{unavailable ? '—' : value}</strong>
  </div>)}</section>;
}

export function ReportPagination({ total, page, size = 10, onPage, loading = false }) {
  const pages = Math.max(1, Math.ceil(total / size));
  return <div className="report-pagination"><span>共 {total.toLocaleString()} 条</span><div><button className="secondary" aria-label="上一页" disabled={loading || page <= 1} onClick={() => onPage(page - 1)}>‹</button>
    <span>{page} / {pages}</span><button className="secondary" aria-label="下一页" disabled={loading || page >= pages} onClick={() => onPage(page + 1)}>›</button></div></div>;
}
