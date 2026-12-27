import './detail-view.css';

export function DetailFields({ fields, single = false }) {
  return <dl className={'detail-fields' + (single ? ' detail-fields--single' : '')}>{fields.map(([label, value, wide]) => <div key={label} className={wide ? 'detail-field-wide' : undefined}>
    <dt>{label}</dt><dd>{value == null || value === '' ? '—' : value}</dd>
  </div>)}</dl>;
}

export function DetailSection({ title, action, children }) {
  return <section className="detail-section"><div className="detail-section-heading"><h3>{title}</h3>{action}</div>{children}</section>;
}

export function DetailRecords({ records, empty = '暂无记录' }) {
  if (!records.length) return <p className="detail-empty">{empty}</p>;
  return <ul className="detail-records">{records.map(record => <li key={record.id}>
    <div className="detail-record-heading"><strong>{record.title}</strong>{record.caption && <span>{record.caption}</span>}</div>
    <DetailFields fields={record.fields} single />
  </li>)}</ul>;
}
