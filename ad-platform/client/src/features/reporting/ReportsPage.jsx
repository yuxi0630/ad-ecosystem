import { useEffect, useRef, useState } from 'react';
import { isPublisherApprovalError, useApprovalNotice } from '../../hooks/useApprovalNotice.js';
import Icon from '../../components/Icon.jsx';
import { Link } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth.js';
import { getReports } from '../../api/reporting.js';
import { roleHome } from '../../constants.js';
import { number, money, rate, cost, total, reportGroups, reportRange, validRange, financeLink } from './reporting.js';
import { ReportHeader, ReportFilters, FilterSelect, ReportMetrics, ReportPagination } from './ReportControls.jsx';
import { useReportDirectory } from './useReportDirectory.js';
import ReportTrend from './ReportTrend.jsx';
import './reporting.css';

const dimensionNames = { ad: '广告', advertiser: '商家', website: '媒体', slot: '广告位', date: '日期' };

export default function ReportsPage() {
  const { user } = useAuth();
  const publisher = user.role === 'PUBLISHER', admin = user.role === 'ADMIN';
  const directory = useReportDirectory();
  const actionRequested = useRef(false);
  const { notice, showApprovalNotice } = useApprovalNotice();
  const [query, setQuery] = useState(() => reportRange());
  const [draft, setDraft] = useState(query);
  const [rangeError, setRangeError] = useState('');
  const [state, setState] = useState({ rows: [], loading: true, error: '' });
  const [dimension, setDimension] = useState(publisher ? 'slot' : 'ad');
  const [page, setPage] = useState(1);
  useEffect(() => {
    let active = true;
    getReports(query).then(rows => {
      if (active) { setState({ rows, loading: false, error: '' }); actionRequested.current = false; }
    }).catch(error => {
      if (!active) return;
      const pending = publisher && isPublisherApprovalError(error);
      setState({ rows: [], loading: false, pending, error: pending ? '' : error.message });
      if (pending && actionRequested.current) showApprovalNotice();
      actionRequested.current = false;
    });
    return () => { active = false; };
  }, [query, user.role, publisher, showApprovalNotice]);
  function apply(next) {
    actionRequested.current = true;
    if (!validRange(next)) { setRangeError('请选择有效日期，单次查询范围不超过一年。'); return; }
    setRangeError(''); setDraft(next); setQuery({ ...next }); setPage(1);
    setState(previous => ({ ...previous, loading: true, error: '' }));
  }
  function select(key, value) {
    setDraft(previous => ({ ...previous, [key]: value, ...(key === 'advertiserId' ? { adId: '' } : {}), ...(key === 'mediaSiteId' ? { slotId: '' } : {}) }));
  }
  const sum = total(state.rows), unavailable = state.loading || !!state.error || state.pending || directory.pending;
  const groups = reportGroups(state.rows, dimension, directory, query);
  const pages = Math.max(1, Math.ceil(groups.length / 10)), current = Math.min(page, pages);
  const metrics = [['曝光量', number(sum.impressions)], ['点击量', number(sum.clicks)], ['点击率', rate(sum), '点击量 ÷ 曝光量'],
    [publisher ? '媒体收益' : '消耗金额', money(publisher ? sum.revenue : sum.spend)], ...(!publisher && !admin ? [['平均点击成本', cost(sum), '消耗金额 ÷ 点击量']] : [])];
  const dimensions = publisher ? ['slot', 'date'] : admin ? ['ad', 'advertiser', 'website', 'slot', 'date'] : ['ad', 'website', 'slot', 'date'];
  const ads = directory.ads.filter(ad => !draft.advertiserId || String(ad.advertiserId) === draft.advertiserId);
  const slots = directory.slots.filter(slot => !draft.mediaSiteId || String(slot.mediaSiteId) === draft.mediaSiteId);
  return <div className="report-page">
    <ReportHeader title="统计报表" loading={state.loading} refresh={() => { directory.reload(); apply(query); }} />
    {notice && <div className="business-toast" role="status"><Icon name="info" size={17} /><span>{notice}</span></div>}
    <ReportFilters draft={draft} setDraft={setDraft} apply={apply} loading={state.loading}>
      {admin && <FilterSelect label="商家" placeholder="全部商家" value={draft.advertiserId} options={directory.advertisers} onChange={value => select('advertiserId', value)} />}
      {!publisher && <FilterSelect label="广告" placeholder="全部广告" value={draft.adId} options={ads} onChange={value => select('adId', value)} />}
      {!publisher && <FilterSelect label="媒体" placeholder="全部媒体" value={draft.mediaSiteId} options={directory.media} onChange={value => select('mediaSiteId', value)} />}
      <FilterSelect label="广告位" placeholder="全部广告位" value={draft.slotId} options={slots.map(slot => ({ ...slot, title: `${slot.title} · ${slot.websiteName}` }))} onChange={value => select('slotId', value)} />
    </ReportFilters>
    {(rangeError || state.error || directory.error) && <p className="error" role="alert">{rangeError || state.error || directory.error}</p>}
    <ReportMetrics metrics={metrics} unavailable={unavailable} />
    {state.loading ? <div className="report-panel report-empty" role="status">正在加载统计数据…</div> : !state.error && <>
      <ReportTrend rows={state.rows} range={query} publisher={publisher} />
      <section className="report-panel report-list" aria-label="效果明细">
        <div className="report-panel-heading"><h2>效果明细</h2><span className="report-range-caption">{query.from} 至 {query.to}</span></div>
        <div className="report-view-tabs" aria-label="统计维度">{dimensions.map(key => <button key={key} type="button" aria-pressed={dimension === key}
          onClick={() => { if (state.pending || directory.pending) { showApprovalNotice(); return; } setDimension(key); setPage(1); }}>按{dimensionNames[key]}</button>)}</div>
        <div className="table-wrap"><table className={'report-data-table report-statistics-table' + (!admin && !publisher ? ' report-statistics-table--extended' : '')}><colgroup>{(!admin && !publisher ? [20, 12, 12, 12, 16, 16, 12] : [20, 14, 14, 14, 20, 18]).map((width, index) => <col key={index} style={{ width: width + '%' }} />)}</colgroup><thead><tr><th>{dimensionNames[dimension]}</th><th>曝光量</th><th>点击量</th><th>点击率</th>
          <th>{publisher ? '媒体收益' : '消耗金额'}</th>{!admin && !publisher && <th>平均点击成本</th>}<th>操作</th></tr></thead>
          <tbody>{groups.slice((current - 1) * 10, current * 10).map(group => <tr key={group.id}>
            <td><strong>{group.title}</strong>{dimension === 'ad' && <small>{admin ? (group.advertiserName || '广告') + ' · ' : ''}#{group.id}</small>}
              {dimension === 'slot' && <small>{group.websiteName || '本站'} · {group.slotFormat || '广告位'}</small>}</td>
            <td>{number(group.impressions)}</td><td>{number(group.clicks)}</td><td>{rate(group)}</td><td className="report-amount">{money(publisher ? group.revenue : group.spend)}</td>
            {!admin && !publisher && <td>{cost(group)}</td>}<td>{Number(publisher ? group.revenue : group.spend) > 0
              ? <Link to={roleHome[user.role] + '/settlements?' + financeLink(query, dimension, group, {})}>{publisher ? '收益明细' : '扣费记录'}</Link>
              : '—'}</td>
          </tr>)}</tbody>{groups.length > 0 && <tfoot><tr><th>合计</th><td>{number(sum.impressions)}</td><td>{number(sum.clicks)}</td><td>{rate(sum)}</td><td>{money(publisher ? sum.revenue : sum.spend)}</td>
            {!admin && !publisher && <td>{cost(sum)}</td>}<td /></tr></tfoot>}</table></div>
        {!groups.length && <p className="report-empty">暂无符合条件的数据</p>}
        <ReportPagination total={groups.length} page={current} onPage={setPage} />
      </section>
    </>}
  </div>;
}
