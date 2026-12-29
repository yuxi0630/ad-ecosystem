import { useEffect, useState } from 'react';
import { request } from '../../api/request.js';
import Badge from '../../components/Badge.jsx';
import DateField from '../../components/DateField.jsx';
import { businessDateTime } from '../../utils.js';
import { labels } from '../../constants.js';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { DetailFields } from '../../components/DetailFields.jsx';
import './operation-logs.css';

const results = { SUCCESS: '成功', FAILURE: '失败' };

const logModules = {
  ADS: '广告管理', MEMBERS: '会员管理', SLOTS: '广告位管理',
  PRODUCTS: '商品管理', CREDENTIALS: '站点凭证', INTEREST: '兴趣档案',
};

const logActions = {
  ADS: { CREATE: '创建广告', EDIT: '编辑广告', SUBMIT: '提交审核', REVIEW_APPROVED: '通过广告审核', REVIEW_REJECTED: '驳回广告', DELIVERY_ACTIVE: '启动投放', DELIVERY_PAUSED: '暂停投放', DELIVERY_FINISHED: '投放到期结束', DELETE: '删除广告', SITE_WITHDRAW: '撤回广告申请' },
  MEMBERS: { RESUBMIT: '重新提交入驻申请', REVIEW_APPROVED: '通过入驻审核', REVIEW_REJECTED: '驳回入驻申请', MEMBER_ACTIVE: '启用会员', MEMBER_DISABLED: '停用会员', ACCOUNT_ACTIVE: '启用账号', ACCOUNT_DISABLED: '停用账号' },
  SLOTS: { CREATE: '创建广告位', UPDATE_ACTIVE: '更新并启用广告位', UPDATE_DISABLED: '更新并停用广告位', DELETE: '删除广告位' },
  PRODUCTS: { BIND: '关联商品' },
  CREDENTIALS: { ISSUE: '签发站点凭证', ROTATE: '重新生成凭证', REVOKE: '停用站点凭证', AUTHORIZE_CONNECTION: '授权站点连接' },
  INTEREST: { REBUILD: '重新计算兴趣', CLEAR: '清除兴趣档案' },
};

const allLogActions = {
  ...Object.assign({}, ...Object.values(logActions)),
  CREATE: '创建记录', DELETE: '删除记录', REVIEW_APPROVED: '通过审核', REVIEW_REJECTED: '驳回申请',
};

const targetNames = { ADS: '广告', MEMBERS: '会员', SLOTS: '广告位', PRODUCTS: '商品', CREDENTIALS: '会员', INTEREST: '兴趣档案' };
const logModuleLabel = module => logModules[module] || module || '其他模块';
const logActionLabel = row => logActions[row.module]?.[row.action] || row.action || '其他操作';
const logTargetLabel = row => row.targetId ? `${targetNames[row.module] || '对象'} #${row.targetId}` : '—';
const logOperatorLabel = row => row.operator || (row.operatorRole === 'SYSTEM' ? '系统自动任务' : '未知人员');

function useOperationLogs(filters, page) {
  const [data, setData] = useState({ items: [], total: 0, error: '', filters: null, page: null });
  const loading = data.filters !== filters || data.page !== page;

  useEffect(() => {
    let active = true;
    const query = new URLSearchParams({ page, size: 6 });
    for (const [name, value] of Object.entries(filters)) {
      if (value) query.set(name, value);
    }
    request('/admin/operation-logs?' + query).then(result => {
      if (active) setData({ ...result, error: '', filters, page });
    }).catch(error => {
      if (active) setData({ items: [], total: 0, error: error.message, filters, page });
    });
    return () => { active = false; };
  }, [filters, page]);

  return { items: loading ? [] : data.items, total: data.total, error: loading ? '' : data.error, loading };
}

export default function OperationLogs() {
  const [filters, setFilters] = useState({});
  const [module, setModule] = useState('');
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
    <form className="card log-filters" onReset={() => { setModule(''); setFilters({}); setPage(1); }} onSubmit={event => {
      event.preventDefault();
      const values = Object.fromEntries(new FormData(event.currentTarget));
      for (const key of ['startTime', 'endTime']) {
        if (values[key]) values[key] = new Date(values[key]).toISOString();
      }
      setPage(1);
      setFilters(values);
    }}>
      <div className="log-filter-main">
      <label>业务模块<select name="module" value={module} onChange={event => setModule(event.target.value)}>
        <option value="">全部模块</option>{Object.entries(logModules).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>
      <label>操作内容<select name="action" key={module} defaultValue="">
        <option value="">全部操作</option>{Object.entries(module ? logActions[module] : allLogActions).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select></label>
      <label>操作结果<select name="result"><option value="">全部结果</option>
        {Object.entries(results).map(([value, label]) => <option value={value} key={value}>{label}</option>)}
      </select></label>
      <label>操作人员编号<input name="operatorId" type="number" min={1} /></label>
      </div>
      <div className="log-filter-secondary">
      <label>开始时间<DateField name="startTime" type="datetime-local" /></label>
      <label>结束时间<DateField name="endTime" type="datetime-local" /></label>
      <label>请求追踪编号<input name="traceId" maxLength={64} /></label>
      <div className="log-filter-actions"><button disabled={loading}>查询</button><button type="reset" className="secondary">重置</button></div>
      </div>
    </form>
    {(error || detailError) && <p className="error" role="alert">{error || detailError}</p>}
    <section className="card business-list">
      <div className="table-wrap"><table className="business-table business-table--logs">
        <thead><tr><th>操作内容 / 对象</th><th>操作人员 / 时间</th><th className="business-status">结果</th><th className="business-operations">详情</th></tr></thead>
        <tbody>{items.map(row => <tr key={row.id}>
          <td><strong>{logActionLabel(row)}</strong><small>{logModuleLabel(row.module)} · {logTargetLabel(row)}</small></td>
          <td>{logOperatorLabel(row)}<small>{businessDateTime(row.time)}</small></td>
          <td className="business-status"><Badge value={row.result} label={results[row.result]} /></td>
          <td className="business-operations"><button className="secondary" onClick={() => openDetail(row.id)}>详情</button></td>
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
    {detail && <BusinessDialog detail label="操作日志详情" title="操作日志" close={() => setDetail(null)}>
      <DetailFields fields={[
        ['记录编号', `#${detail.id}`], ['操作时间', businessDateTime(detail.time)],
        ['操作人员', logOperatorLabel(detail)], ['人员类型', detail.operatorRole === 'SYSTEM' ? '系统自动任务' : labels[detail.operatorRole] || detail.operatorRole],
        ['业务模块', logModuleLabel(detail.module)], ['操作内容', logActionLabel(detail)],
        ['操作对象', logTargetLabel(detail)], ['操作结果', results[detail.result]],
      ]} />
      <section className="log-technical"><h3>技术信息</h3><DetailFields fields={[
        ['模块代码', detail.module], ['操作代码', detail.action], ['请求追踪编号', detail.traceId, true],
      ]} /></section>
    </BusinessDialog>}
  </>;
}
