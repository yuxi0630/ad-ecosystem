import { useState } from 'react';
import { request } from '../../api/request.js';
import { useOperationLogs } from '../../hooks/useOperationLogs.js';
import Badge from '../../components/Badge.jsx';
import DateField from '../../components/DateField.jsx';
import { formatDateTime } from '../../utils.js';

const inputs = {
  operatorId: '操作人员编号', module: '模块', action: '操作类型', traceId: '追踪标识',
  startTime: '开始时间', endTime: '结束时间'
};
const results = { SUCCESS: '成功', FAILURE: '失败' };

export default function OperationLogs() {
  const [filters, setFilters] = useState({});
  const [page, setPage] = useState(1);
  const [detail, setDetail] = useState(null);
  const [detailError, setDetailError] = useState('');
  const { items, total, error, loading } = useOperationLogs(filters, page);
  const pages = Math.max(1, Math.ceil(total / 6));

  async function openDetail(id) {
    setDetailError('');
    try {
      setDetail(await request('/admin/operation-logs/' + id));
    } catch (error) {
      setDetailError(error.message);
    }
  }

  return <>
    <div className="page-heading"><div><h1>操作日志</h1></div></div>
    <form className="card filters business-filters" onSubmit={event => {
      event.preventDefault();
      const values = Object.fromEntries(new FormData(event.currentTarget));
      for (const key of ['startTime', 'endTime']) {
        if (values[key]) values[key] = new Date(values[key]).toISOString();
      }
      setPage(1);
      setFilters(values);
    }}>
      {Object.entries(inputs).map(([name, label]) => <label key={name}>{label}
        {name.endsWith('Time') ? <DateField name={name} type="datetime-local" />
          : <input name={name} type={name === 'operatorId' ? 'number' : 'text'}
            min={name === 'operatorId' ? 1 : undefined} maxLength={64} />}
      </label>)}
      <label>操作结果<select name="result"><option value="">全部</option>
        {Object.entries(results).map(([value, label]) => <option value={value} key={value}>{label}</option>)}
      </select></label>
      <button>筛选</button>
    </form>
    {(error || detailError) && <p className="error" role="alert">{error || detailError}</p>}
    <section className="card business-list">
      <div className="table-wrap"><table className="business-table business-table--logs">
        <thead><tr><th>操作 / 对象</th><th>操作人员 / 时间</th><th>操作结果</th><th>操作</th></tr></thead>
        <tbody>{items.map(row => <tr key={row.id}>
          <td><strong>{row.module} / {row.action}</strong><small>{row.targetId || '—'}</small></td>
          <td>{row.operator || row.operatorRole}<small>{formatDateTime(row.time)}</small></td>
          <td><Badge value={row.result} label={results[row.result]} /></td>
          <td><button className="secondary" onClick={() => openDetail(row.id)}>详情</button></td>
        </tr>)}</tbody>
      </table></div>
      {loading ? <p className="empty">加载中…</p> : !items.length && <p className="empty">暂无符合条件的记录</p>}
      <div className="actions business-pagination">
        <span>共 {total} 条</span>
        <button className="secondary" disabled={page <= 1} onClick={() => setPage(page - 1)}>上一页</button>
        <span>{page} / {pages}</span>
        <button className="secondary" disabled={page >= pages} onClick={() => setPage(page + 1)}>下一页</button>
      </div>
    </section>
    {detail && <div className="overlay"><section className="modal" role="dialog" aria-modal="true" aria-label="操作日志详情">
      <div className="dialog-heading">
        <h2>操作日志详情</h2>
        <button className="dialog-dismiss" type="button" aria-label="关闭" onClick={() => setDetail(null)}>×</button>
      </div>
      <p>{detail.module} / {detail.action} · {results[detail.result]}</p>
      <p>操作人员 {detail.operator || '系统'}（{detail.operatorRole}）</p>
      <p>操作对象 {detail.targetId || '—'}</p>
      <p>{formatDateTime(detail.time)}</p>
      {detail.description && <p>{detail.description}</p>}
      <p>追踪标识 {detail.traceId}</p>
    </section></div>}
  </>;
}

