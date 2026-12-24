import SlotEditor from './SlotEditor.jsx';
import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { getMember } from '../../api/member.js';
import { chargeDetails, interestDetail, listBusiness } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { publisherApprovalError, publisherConnectionErrors, useBusiness } from '../../hooks/useBusiness.js';
import { labels } from '../../constants.js';
import Badge from '../../components/Badge.jsx';
import Icon from '../../components/Icon.jsx';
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

function information(kind, row) {
  if (kind === 'slots') return row.format + ' · ' + row.size;
  if (kind === 'reports') return row.impressions + ' 次曝光 / ' + row.ctr;
  return row.tags || detailValue('period', row.period ?? '');
}

export default function BusinessPage({ kind }) {
  const { user } = useAuth();
  const [params, setParams] = useSearchParams();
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
  const [notice, setNotice] = useState('');
  const noticeTimer = useRef(null);
  useEffect(() => () => clearTimeout(noticeTimer.current), []);
  const resumeCreate = slots && user.role === 'PUBLISHER' && params.get('create') === '1';
  useEffect(() => {
    if (!resumeCreate) return;
    let active = true;
    listBusiness('slots', user.role).then(() => {
      if (!active) return;
      setEdit({ title: '', siteId: '', positionCode: '', status: 'ACTIVE' });
      setParams(previous => { const next = new URLSearchParams(previous); next.delete('create'); return next; }, { replace: true });
    }).catch(error => { if (active) setDetailError(error.message); });
    return () => { active = false; };
  }, [resumeCreate, user.role, setParams]);

  async function createSlot() {
    setDetailError('');
    if (user.role === 'PUBLISHER') {
      try {
        await listBusiness('slots', user.role);
      } catch (error) {
        if (error.message === '请先连接广告平台') {
          try {
            const member = await getMember(false);
            window.location.assign(new URL('/ad-platform?intent=create-slot', member.website_url).href);
          } catch (failure) { setDetailError(failure.message); }
          return;
        }
        if (error.message === publisherApprovalError || publisherConnectionErrors.includes(error.message)) {
          clearTimeout(noticeTimer.current);
          setNotice(error.message === publisherApprovalError ? '请等待管理员审核' : error.message);
          noticeTimer.current = setTimeout(() => setNotice(''), 1000);
        } else {
          setDetailError(error.message);
        }
        return;
      }
    }
    clearTimeout(noticeTimer.current);
    setNotice('');
    setEdit({ title: '', siteId: '', positionCode: '', status: 'ACTIVE' });
  }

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
      {slots && <button onClick={createSlot}>＋ 新建广告位</button>}
    </div>
    {notice && <div className="business-toast" role="status"><Icon name="info" size={17} /><span>{notice}</span></div>}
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
              <button className="danger" onClick={() => setDetail({ item: row, removeSlot: true })}>删除</button>
            </>}
            {interests && <>
              <button className="secondary" onClick={() => run(row)}>重新计算</button>
              <button className="danger" onClick={() => setDetail({ item: row, clear: true })}>清除档案</button>
            </>}
          </div></td>
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && <SlotEditor slot={edit} rows={rows} admin={user.role === 'ADMIN'} error={visibleError} save={run} close={() => setEdit(null)} />}
    {detail && <BusinessDialog label="业务详情" title={detail.item.title} close={() => setDetail(null)}>
      {detail.removeSlot && <p>确认删除此广告位？删除后该位置停止投放，可重新创建。</p>}
      {detail.removeSlot && visibleError && <p className="error" role="alert">{visibleError}</p>}
      {Object.entries(detail.item).map(([key, value]) => <p key={key}><small>{key}</small>{detailValue(key, value)}</p>)}
      {detail.charges && <section>
        <h3>计费明细</h3>
        {detail.charges.length ? <ul>{detail.charges.map(charge => <li key={charge.id}>
          #{charge.id} · {charge.billingType} · ¥{charge.amount} · {charge.result === 'CHARGED' ? '已计费' : '预算不足'}
        </li>)}</ul> : <p>暂无计费明细</p>}
      </section>}
      {detail.removeSlot && <button className="danger" onClick={async () => {
        if (await act(detail.item, true)) setDetail(null);
      }}>确认删除</button>}
      {detail.clear && <button className="danger" onClick={async () => {
        if (await act(detail.item, true)) setDetail(null);
      }}>确认清除档案</button>}
    </BusinessDialog>}
  </>;
}
