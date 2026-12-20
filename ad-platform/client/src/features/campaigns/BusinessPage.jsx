import { chargeDetails, interestDetail } from "../../api/business.js";
import { useState } from 'react';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { labels } from '../../constants.js';
import Badge from '../../components/Badge.jsx';
const titles = {
  ads: '广告管理',
  slots: '广告位管理',
  interests: '用户兴趣档案',
  reports: '统计报表',
  settlements: '历史结算',
  logs: '操作日志'
};
const fields = {
  ads: {
    title: '广告标题',
    description: '广告文案',
    productId: '商品标识',
    imageUrl: '素材地址',
    billingType: ['计费方式', 'CPM', 'CPC'],
    unitPrice: '计费单价',
    totalBudget: '总预算',
    startTime: '开始日期',
    endTime: '结束日期'
  },
  slots: {
    title: '广告位名称',
    siteId: '媒体站点',
    format: ['形式', '横幅', '侧边栏', '信息流'],
    size: '尺寸'
  }
};

const statusColumns = {
  ads: [
    { key: 'auditStatus', title: '审核状态', options: { DRAFT: '草稿', PENDING: labels.PENDING, APPROVED: labels.APPROVED, REJECTED: labels.REJECTED } },
    { key: 'deliveryStatus', title: '投放状态', options: { INACTIVE: '未投放', ACTIVE: '投放中', PAUSED: '已暂停', FINISHED: '已结束', BUDGET_EXHAUSTED: '预算耗尽' } },
  ],
  slots: [{ key: 'status', title: '启用状态', options: { ACTIVE: labels.ACTIVE, DISABLED: labels.DISABLED } }],
  logs: [{ key: 'result', title: '操作结果', options: { 成功: '成功', 失败: '失败' } }],
  settlements: [{ key: 'status', title: '结算状态' }],
};

export default function BusinessPage({
  kind
}) {
  const {
    user
  } = useAuth();
  const [query, Q] = useState(''),
    [selectedStatuses, setSelectedStatuses] = useState({}),
    [page, P] = useState(1),
    [edit, E] = useState(null),
    [detail, D] = useState(null),
    [notice, N] = useState(''),
    [from, F] = useState(''),
    [to, T] = useState('');
  const {
    rows,
    error,
    loading,
    act
  } = useBusiness(kind, user.role, kind === 'reports' ? from : undefined, kind === 'reports' ? to : undefined);
  const trend = useBusiness(kind === 'reports' ? 'trend' : null, user.role, from, to);
  const admin = user.role === 'ADMIN';
  const columns = statusColumns[kind] || [];
  const filtered = rows.filter(row => {
    const date = (row.date || row.time || row.startTime || '').slice(0, 10);
    return JSON.stringify(row).toLowerCase().includes(query.toLowerCase())
      && columns.every(({ key }) => !selectedStatuses[key] || row[key] === selectedStatuses[key])
      && (!from || date >= from)
      && (!to || date <= to);
  });
  const pages = Math.max(1, Math.ceil(filtered.length / 6));
  const current = Math.min(page, pages);
  async function run(r, action) {
    if (await act(r, false, action)) {
      E(null);
      N('操作已完成');
    }
  }
  return <><div className="page-heading"><div><h1>{titles[kind]}</h1></div>{fields[kind] && (!admin || kind === 'slots') && <button onClick={() => E(kind === 'ads' ? {
        title: '',
        description: '',
        productId: 1,
        imageUrl: '',
        targetUrl: 'http://localhost:3001/products/1',
        category: '数码',
        tags: '设计',
        billingType: 'CPC',
        unitPrice: 1,
        totalBudget: 1000,
        startTime: new Date().toISOString().slice(0, 10),
        endTime: new Date(Date.now() + 30 * 86_400_000).toISOString().slice(0, 10),
        auditStatus: 'DRAFT',
        deliveryStatus: 'INACTIVE',
        spentAmount: 0
      } : {
        title: '',
        siteId: '',
        format: '横幅',
        size: '1200×240',
        status: 'ACTIVE'
      })}>＋ 新建{kind === 'ads' ? '广告' : '广告位'}</button>}</div>{error && <p className="error" role="alert">{error}</p>}{notice && <p className="notice" role="status">{notice}</p>}<div className="card filters business-filters">
      <label>搜索
        <input placeholder={kind === 'logs' ? '操作人员 / 模块 / 追踪标识' : '搜索名称或标识'}
          value={query} onChange={event => { Q(event.target.value); P(1); }} />
      </label>
      {columns.map(({ key, title, options }) => {
        const values = new Set([...Object.keys(options || {}), ...rows.map(row => row[key]).filter(Boolean)]);
        return (
          <label key={key}>{title}
            <select value={selectedStatuses[key] || ''} onChange={event => {
              setSelectedStatuses({ ...selectedStatuses, [key]: event.target.value });
              P(1);
            }}>
              <option value="">全部</option>
              {Array.from(values, value => <option key={value} value={value}>{options?.[value] || value}</option>)}
            </select>
          </label>
        );
      })}
      <label>开始日期<input type="date" value={from} onChange={event => { F(event.target.value); P(1); }} /></label>
      <label>结束日期<input type="date" value={to} onChange={event => { T(event.target.value); P(1); }} /></label>
    </div>
    {kind === 'reports' && <section className="metrics">{['曝光', '点击', '消耗', '媒体收益'].map((t, i) => <div className="card" key={t}><small>{t}</small><h1>{filtered.reduce((n, r) => n + Number(r[['impressions', 'clicks', 'spend', 'revenue'][i]] || 0), 0).toLocaleString()}</h1></div>)}</section>}{kind === 'reports' && <section className="card"><h2>曝光趋势</h2><div className="trend" role="img" aria-label="每日曝光趋势">{trend.rows.map(r => <div key={r.date}><span style={{
            height: Math.max(4, r.impressions / 80) + 'px'
          }} /><small>{r.date}</small><small>{r.impressions}</small></div>)}</div></section>}<section className="card business-list">
      <div className="table-wrap">
        <table className={'business-table business-table--' + kind}>
          <thead>
            <tr>
              <th scope="col">名称 / 标识</th>
              <th scope="col">业务信息</th>
              {columns.map(({ key, title }) => <th key={key} scope="col" className="business-status">{title}</th>)}
              <th scope="col" className="business-operations">操作</th>
            </tr>
          </thead>
          <tbody>
            {filtered.slice((current - 1) * 6, current * 6).map(r => <tr key={r.id}>
              <td><strong>{r.title}</strong><small>#{r.id}</small></td>
              <td>{kind === 'ads' ? r.billingType + ' · ¥' + r.totalBudget : kind === 'slots' ? r.format + ' · ' + r.size : kind === 'logs' ? r.operator + ' · ' + r.time : kind === 'reports' ? r.impressions + ' 次曝光 / ' + r.ctr : r.tags || r.period}</td>
              {columns.map(({ key, options }) => (
                <td key={key} className="business-status">
                  {r[key] ? <Badge value={r[key]} label={options?.[r[key]] || r[key]} /> : '—'}
                </td>
              ))}
              <td className="business-operations">
                <div className="actions"><button className="secondary" onClick={async () => {
                  if (!['interests', 'reports'].includes(kind)) return D(r);
                  if (kind === 'reports') {
                    try { D({ ...r, charges: await chargeDetails(r) }); }
                    catch (error) { N(error.message); }
                    return;
                  }
                  try {
                    const item = await interestDetail(r.id);
                    D({ ...r, sites: item.sites.join(' / '), history: JSON.stringify(item.profile.history), interests: JSON.stringify(item.profile.weights) });
                  } catch (error) { N(error.message); }
                }}>详情</button>{fields[kind] && (!admin || kind === 'slots') && <button className="secondary" onClick={() => E({
                  ...r
                })}>编辑</button>}{kind === 'ads' && admin && r.auditStatus === 'PENDING' && <><button onClick={() => run({
                    ...r,
                    auditStatus: 'APPROVED'
                  })}>通过</button><button className="secondary" onClick={() => D({
                    ...r,
                    reject: true
                  })}>驳回</button></>}{kind === 'ads' && !admin && <button disabled={r.auditStatus === 'PENDING'} onClick={() => run({
                  ...r,
                  ...(r.auditStatus === 'APPROVED' ? {
                    deliveryStatus: r.deliveryStatus === 'ACTIVE' ? 'PAUSED' : 'ACTIVE'
                  } : {
                    auditStatus: 'PENDING'
                  })
                }, r.auditStatus === 'APPROVED' ? 'delivery' : 'submit')}>{r.auditStatus === 'APPROVED' ? r.deliveryStatus === 'ACTIVE' ? '暂停' : '启动投放' : '提交审核'}</button>}{kind === 'slots' && <button onClick={() => run({
                  ...r,
                  status: r.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
                })}>{r.status === 'ACTIVE' ? '停用' : '启用'}</button>}{kind === 'interests' && <button className="secondary" onClick={() => run(r)}>重新计算</button>}{kind === 'interests' && <button className="danger" onClick={() => D({
                  ...r,
                  clear: true
                })}>清除档案</button>}</div>
              </td>
            </tr>)}
          </tbody>
        </table>
      </div>
      {loading ? <p className="empty">加载中…</p> : !filtered.length && <p className="empty">暂无符合条件的数据</p>}
      <div className="actions business-pagination">
        <span>共 {filtered.length} 条</span>
        <button className="secondary" disabled={current === 1} onClick={() => P(current - 1)}>上一页</button>
        <span>{current} / {pages}</span>
        <button className="secondary" disabled={current === pages} onClick={() => P(current + 1)}>下一页</button>
      </div>
    </section>
    {edit && <div className="overlay"><section className="modal" role="dialog" aria-modal="true" aria-label="编辑业务"><h2>{edit.id ? '编辑' : '新建'}{titles[kind]}</h2><form onSubmit={e => {
          e.preventDefault();
          run(edit);
        }}>{Object.entries(fields[kind]).filter(([key]) => key !== 'siteId' || admin).map(([k, label]) => <label key={k}>{Array.isArray(label) ? label[0] : label}{Array.isArray(label) ? <select value={k.endsWith('Time') ? (edit[k] || '').slice(0, 10) : edit[k]} onChange={e => E({
              ...edit,
              [k]: e.target.value
            })}>{label.slice(1).map(v => <option key={v}>{v}</option>)}</select> : <input required type={['unitPrice', 'totalBudget', 'productId'].includes(k) ? 'number' : k.endsWith('Time') ? 'date' : 'text'} min={k === 'productId' ? 1 : 0.01} step="any" value={k.endsWith('Time') ? (edit[k] || '').slice(0, 10) : edit[k]} onChange={e => E({
              ...edit,
              [k]: e.target.value
            })} />}</label>)}{error && <p className="error">{error}</p>}<div className="actions"><button>保存</button><button type="button" className="secondary" onClick={() => E(null)}>取消</button></div></form></section></div>}{detail && <div className="overlay"><section className="modal" role="dialog" aria-modal="true" aria-label="业务详情"><h2>{detail.title}</h2>{Object.entries(detail).filter(([k]) => !['reject', 'clear', 'charges'].includes(k)).map(([k, v]) => <p key={k}><small>{k}</small>{String(v)}</p>)}{detail.charges && <section>
          <h3>计费明细</h3>
          {detail.charges.length ? <ul>{detail.charges.map(charge => <li key={charge.id}>
            #{charge.id} · {charge.billingType} · ¥{charge.amount} · {charge.result === 'CHARGED' ? '已计费' : '预算不足'}
          </li>)}</ul> : <p>暂无计费明细</p>}
        </section>}{detail.reject && <form onSubmit={async e => {
          e.preventDefault();
          const reason = new FormData(e.currentTarget).get('reason');
          await run({
            ...detail,
            reject: undefined,
            auditStatus: 'REJECTED',
            reason
          });
          D(null);
        }}><label>驳回原因<textarea name="reason" required /></label><button>确认驳回</button></form>}{detail.clear && <button className="danger" onClick={async () => {
          if (await act(detail, true)) D(null);
        }}>确认清除档案</button>}<button className="secondary" onClick={() => D(null)}>关闭</button></section></div>}</>;
}
