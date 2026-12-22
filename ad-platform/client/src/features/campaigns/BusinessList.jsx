import DateField from '../../components/DateField.jsx';

export function BusinessFilters({ filters, columns, rows, placeholder = '搜索名称或标识' }) {
  return <div className="card filters business-filters">
    <label>搜索
      <input placeholder={placeholder} value={filters.query} onChange={event => filters.changeQuery(event.target.value)} />
    </label>
    {columns.map(({ key, title, options }) => {
      const values = new Set([...Object.keys(options || {}), ...rows.map(row => row[key]).filter(Boolean)]);
      return <label key={key}>{title}
        <select value={filters.statuses[key] || ''} onChange={event => filters.changeStatus(key, event.target.value)}>
          <option value="">全部</option>
          {Array.from(values, value => <option key={value} value={value}>{options?.[value] || value}</option>)}
        </select>
      </label>;
    })}
    <label>开始日期<DateField value={filters.from} onChange={event => filters.changeFrom(event.target.value)} /></label>
    <label>结束日期<DateField value={filters.to} onChange={event => filters.changeTo(event.target.value)} /></label>
  </div>;
}

export function BusinessList({ listing, loading, empty = '暂无符合条件的数据', children }) {
  const { matches, current, pages, setPage } = listing;
  return <section className="card business-list">
    <div className="table-wrap">{children}</div>
    {loading ? <p className="empty">加载中…</p> : !matches.length && <p className="empty">{empty}</p>}
    <div className="actions business-pagination">
      <span>共 {matches.length} 条</span>
      <button className="secondary" disabled={current === 1} onClick={() => setPage(current - 1)}>上一页</button>
      <span>{current} / {pages}</span>
      <button className="secondary" disabled={current === pages} onClick={() => setPage(current + 1)}>下一页</button>
    </div>
  </section>;
}

export function BusinessDialog({ label, title, close, children }) {
  return <div className="overlay">
    <section className="modal" role="dialog" aria-modal="true" aria-label={label}>
      <div className="dialog-heading">
        <h2>{title}</h2>
        <button className="dialog-dismiss" type="button" aria-label="关闭" onClick={close}>×</button>
      </div>
      {children}
    </section>
  </div>;
}
