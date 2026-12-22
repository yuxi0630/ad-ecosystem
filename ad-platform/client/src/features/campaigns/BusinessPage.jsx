import { useState } from 'react';
import { chargeDetails, interestDetail } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { labels } from '../../constants.js';
import Badge from '../../components/Badge.jsx';
import { formatDate, formatDateTime } from '../../utils.js';
import { BusinessDialog, BusinessFilters, BusinessList } from './BusinessList.jsx';
import { useBusinessFilters } from './useBusinessFilters.js';

const titles = {
  slots: '广告位管理',
  interests: '用户兴趣档案',
  reports: '统计报表',
  settlements: '历史结算',
};
const statusColumns = {
  slots: [{ key: 'status', title: '启用状态', options: { ACTIVE: labels.ACTIVE, DISABLED: labels.DISABLED } }],
  settlements: [{ key: 'status', title: '结算状态' }],
};
const metrics = [['impressions', '曝光'], ['clicks', '点击'], ['spend', '消耗'], ['revenue', '媒体收益']];

function detailValue(key, value) {
  if (typeof value !== 'string') return String(value);
  if (['date', 'period'].includes(key) && /^\d{4}-\d{2}-\d{2}$/.test(value)) return formatDate(value);
  if (/^\d{4}-\d{2}-\d{2}T/.test(value) && !Number.isNaN(Date.parse(value))) return formatDateTime(value);
  return value;
}

function ReportSummary({ matches, trend }) {
  return <>
    <section className="metrics">{metrics.map(([key, label]) => <div className="card" key={key}>
      <small>{label}</small><h1>{matches.reduce((total, row) => total + Number(row[key] || 0), 0).toLocaleString()}</h1>
    </div>)}</section>
    <section className="card">
      <h2>曝光趋势</h2>
      <div className="trend" role="img" aria-label="每日曝光趋势">{trend.map(row => <div key={row.date}>
        <span style={{ height: Math.max(4, row.impressions / 80) + 'px' }} />
        <small>{formatDate(row.date)}</small><small>{row.impressions}</small>
      </div>)}</div>
    </section>
  </>;
}

function SlotEditor({ slot, admin, error, save, close }) {
  const [draft, setDraft] = useState(slot);
  const change = key => event => setDraft(previous => ({ ...previous, [key]: event.target.value }));
  return <BusinessDialog label="编辑业务" title={(slot.id ? '编辑' : '新建') + titles.slots} close={close}>
    <form onSubmit={event => { event.preventDefault(); save(draft); }}>
      <label>广告位名称<input required value={draft.title} onChange={change('title')} /></label>
      {admin && <label>媒体站点<input required value={draft.siteId} onChange={change('siteId')} /></label>}
      <label>形式<select value={draft.format} onChange={change('format')}><option>横幅</option><option>侧边栏</option><option>信息流</option></select></label>
      <label>尺寸<input required value={draft.size} onChange={change('size')} /></label>
      {error && <p className="error">{error}</p>}
      <div className="actions"><button>保存</button><button type="button" className="secondary" onClick={close}>取消</button></div>
    </form>
  </BusinessDialog>;
}

function information(kind, row) {
  if (kind === 'slots') return row.format + ' · ' + row.size;
  if (kind === 'reports') return row.impressions + ' 次曝光 / ' + row.ctr;
  return row.tags || detailValue('period', row.period ?? '');
}

export default function BusinessPage({ kind }) {
  const { user } = useAuth();
  const filters = useBusinessFilters();
  const reports = kind === 'reports';
  const slots = kind === 'slots';
  const interests = kind === 'interests';
  const { rows, visibleError, loading, act } = useBusiness(kind, user.role, reports ? filters.from : undefined, reports ? filters.to : undefined);
  const trend = useBusiness(reports ? 'trend' : null, user.role, filters.from, filters.to);
  const columns = statusColumns[kind] || [];
  const listing = filters.filter(rows, columns, row => (row.date || row.time || '').slice(0, 10));
  const [edit, setEdit] = useState(null);
  const [detail, setDetail] = useState(null);
  const [detailError, setDetailError] = useState('');

  async function run(row) {
    if (await act(row)) setEdit(null);
  }

  async function openDetail(row) {
    setDetailError('');
    try {
      if (reports) {
        setDetail({ item: row, charges: await chargeDetails(row) });
      } else if (interests) {
        const { sites, profile } = await interestDetail(row.id);
        setDetail({ item: { ...row, sites: sites.join(' / '), history: JSON.stringify(profile.history), interests: JSON.stringify(profile.weights) } });
      } else {
        setDetail({ item: row });
      }
    } catch (error) {
      setDetailError(error.message);
    }
  }

  return <>
    <div className="page-heading">
      <h1>{titles[kind]}</h1>
      {slots && <button onClick={() => setEdit({ title: '', siteId: '', format: '横幅', size: '1200×240', status: 'ACTIVE' })}>＋ 新建广告位</button>}
    </div>
    {(visibleError || detailError) && <p className="error" role="alert">{visibleError || detailError}</p>}
    <BusinessFilters filters={filters} columns={columns} rows={rows} />
    {reports && <ReportSummary matches={listing.matches} trend={trend.rows} />}
    <BusinessList listing={listing} loading={loading}>
      <table className={'business-table business-table--' + kind}>
        <thead><tr>
          <th scope="col">名称 / 标识</th>
          <th scope="col" className="business-information">业务信息</th>
          {columns.map(({ key, title }) => <th key={key} scope="col" className="business-status">{title}</th>)}
          <th scope="col" className="business-operations">操作</th>
        </tr></thead>
        <tbody>{listing.visibleRows.map(row => <tr key={row.id}>
          <td><strong>{row.title}</strong><small>#{row.id}</small></td>
          <td>{information(kind, row)}</td>
          {columns.map(({ key, options }) => <td key={key} className="business-status">
            {row[key] ? <Badge value={row[key]} label={options?.[row[key]] || row[key]} /> : '—'}
          </td>)}
          <td className="business-operations"><div className="actions">
            <button className="secondary" onClick={() => openDetail(row)}>详情</button>
            {slots && <>
              <button className="secondary" onClick={() => setEdit(row)}>编辑</button>
              <button onClick={() => run({ ...row, status: row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE' })}>
                {row.status === 'ACTIVE' ? '停用' : '启用'}
              </button>
            </>}
            {interests && <>
              <button className="secondary" onClick={() => run(row)}>重新计算</button>
              <button className="danger" onClick={() => setDetail({ item: row, clear: true })}>清除档案</button>
            </>}
          </div></td>
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && <SlotEditor slot={edit} admin={user.role === 'ADMIN'} error={visibleError} save={run} close={() => setEdit(null)} />}
    {detail && <BusinessDialog label="业务详情" title={detail.item.title} close={() => setDetail(null)}>
      {Object.entries(detail.item).map(([key, value]) => <p key={key}><small>{key}</small>{detailValue(key, value)}</p>)}
      {detail.charges && <section>
        <h3>计费明细</h3>
        {detail.charges.length ? <ul>{detail.charges.map(charge => <li key={charge.id}>
          #{charge.id} · {charge.billingType} · ¥{charge.amount} · {charge.result === 'CHARGED' ? '已计费' : '预算不足'}
        </li>)}</ul> : <p>暂无计费明细</p>}
      </section>}
      {detail.clear && <button className="danger" onClick={async () => {
        if (await act(detail.item, true)) setDetail(null);
      }}>确认清除档案</button>}
    </BusinessDialog>}
  </>;
}
