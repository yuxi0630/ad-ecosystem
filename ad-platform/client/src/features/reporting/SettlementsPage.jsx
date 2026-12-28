import { useEffect, useRef, useState } from 'react';
import { isPublisherApprovalError, useApprovalNotice } from '../../hooks/useApprovalNotice.js';
import Icon from '../../components/Icon.jsx';
import { useSearchParams } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth.js';
import { getBillingRecords, getStatementHistory } from '../../api/reporting.js';
import { money, number, reportRange, validRange } from './reporting.js';
import { ReportHeader, ReportFilters, FilterSelect, ReportMetrics, ReportPagination } from './ReportControls.jsx';
import { useReportDirectory } from './useReportDirectory.js';
import { FinanceStatus, BillingTable, StatementDetail } from './FinanceDetails.jsx';
import './reporting.css';

export default function SettlementsPage() {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const admin = user.role === 'ADMIN', publisher = user.role === 'PUBLISHER';
  const directory = useReportDirectory();
  const actionRequested = useRef(false);
  const { notice, showApprovalNotice } = useApprovalNotice();
  const tabs = admin ? [['records', '广告主扣费记录'], ['advertiser', '广告主账单'], ['publisher', '媒体结算单']]
    : publisher ? [['records', '收益明细'], ['publisher', '媒体结算单']] : [['records', '扣费记录'], ['advertiser', '历史账单']];
  const [request, setRequest] = useState(() => {
    const filters = { ...reportRange() };
    if (validRange({ from: params.get('from'), to: params.get('to') })) { filters.from = params.get('from'); filters.to = params.get('to'); }
    for (const key of ['adId', 'mediaSiteId', 'slotId', ...(admin ? ['advertiserId'] : [])]) if (params.get(key)) filters[key] = params.get(key);
    return { tab: tabs.some(([key]) => key === params.get('tab')) ? params.get('tab') : 'records', filters, page: 1 };
  });
  const [draft, setDraft] = useState(request.filters);
  const [state, setState] = useState({ items: [], total: 0, amount: 0, loading: true, error: '' });
  const [rangeError, setRangeError] = useState('');
  const [detail, setDetail] = useState(null);
  const records = request.tab === 'records';
  useEffect(() => {
    let active = true;
    const params = { ...request.filters, page: request.page, pageSize: 10 };
    const load = request.tab === 'records' ? getBillingRecords(params)
      : getStatementHistory({ ...params, kind: request.tab === 'publisher' ? 'PUBLISHER' : 'ADVERTISER' }, admin);
    load.then(data => { if (active) { setState({ ...data, loading: false, error: '' }); actionRequested.current = false; } })
      .catch(error => {
        if (!active) return;
        const pending = publisher && isPublisherApprovalError(error);
        setState({ items: [], total: 0, amount: 0, loading: false, pending, error: pending ? '' : error.message });
        if (pending && actionRequested.current) showApprovalNotice();
        actionRequested.current = false;
      });
    return () => { active = false; };
  }, [request, user.role, admin, publisher, showApprovalNotice]);
  function apply(filters, tab = request.tab, page = 1) {
    actionRequested.current = true;
    if (!validRange(filters)) { setRangeError('请选择有效日期，单次查询范围不超过一年。'); return; }
    setRangeError(''); setDraft(filters); setRequest({ filters: { ...filters }, tab, page }); setDetail(null);
    setState(previous => ({ ...previous, loading: true, error: '' }));
  }
  function changeTab(tab) { apply({ from: request.filters.from, to: request.filters.to }, tab); }
  function select(key, value) { setDraft(previous => ({ ...previous, [key]: value, ...(key === 'advertiserId' ? { adId: '' } : {}), ...(key === 'mediaSiteId' ? { slotId: '' } : {}) })); }
  const kindPublisher = request.tab === 'publisher';
  const metrics = records ? [[publisher ? '本站收益' : '实际扣费', money(state.amount)], [publisher ? '有效收益笔数' : '已计费笔数', number(state.chargedCount)], ['未扣费笔数', number(state.skippedCount)]]
    : [[kindPublisher ? '结算收益' : '账单消耗', money(state.amount)], ['账单数量', number(state.total)], ['结算天数', number(state.days)]];
  const accounts = kindPublisher ? directory.media.map(media => ({ id: media.memberId, title: media.title })) : directory.advertisers;
  const ads = directory.ads.filter(ad => !draft.advertiserId || String(ad.advertiserId) === draft.advertiserId);
  const title = tabs.find(([key]) => key === request.tab)?.[1];
  return <div className="report-page finance-page">
    <ReportHeader title="历史结算" loading={state.loading} refresh={() => { directory.reload(); apply(request.filters); }} />
    <div className="finance-nav" aria-label="财务记录类型">{tabs.map(([key, title]) => <button key={key} type="button" aria-pressed={request.tab === key} onClick={() => changeTab(key)}>{title}</button>)}</div>
    <ReportFilters draft={draft} setDraft={setDraft} apply={apply} loading={state.loading} label="财务筛选">
      {records ? <>
        {admin && <FilterSelect label="商家" placeholder="全部商家" options={directory.advertisers} value={draft.advertiserId} onChange={value => select('advertiserId', value)} />}
        {!publisher && <FilterSelect label="广告" placeholder="全部广告" options={ads} value={draft.adId} onChange={value => select('adId', value)} />}
        {!publisher && <FilterSelect label="媒体" placeholder="全部媒体" options={directory.media} value={draft.mediaSiteId} onChange={value => select('mediaSiteId', value)} />}
        {publisher && <FilterSelect label="广告位" placeholder="全部广告位" options={directory.slots} value={draft.slotId} onChange={value => select('slotId', value)} />}
        <FilterSelect label="计费状态" options={[{ id: 'CHARGED', title: '已计费' }, { id: 'SKIPPED_BUDGET', title: '未扣费' }]} value={draft.result} onChange={value => select('result', value)} />
      </> : admin && <FilterSelect label={kindPublisher ? '媒体' : '商家'} placeholder={kindPublisher ? '全部媒体' : '全部商家'} options={accounts} value={draft.memberId} onChange={value => select('memberId', value)} />}
    </ReportFilters>
    {(rangeError || state.error || directory.error) && <p className="error" role="alert">{rangeError || state.error || directory.error}</p>}
    {notice && <div className="business-toast" role="status"><Icon name="info" size={17} /><span>{notice}</span></div>}
    <ReportMetrics metrics={metrics} unavailable={state.loading || !!state.error || state.pending || directory.pending} />
    <section className="report-panel report-list" aria-label={title}>
      <div className="report-panel-heading"><h2>{title}</h2><span className="report-range-caption">{request.filters.from} 至 {request.filters.to}</span></div>
      {state.loading ? <p className="report-empty" role="status">正在加载记录…</p> : !state.error && <>
        {records ? <BillingTable rows={state.items} admin={admin} publisher={publisher} />
          : <div className="table-wrap"><table className="report-data-table finance-statement-table"><colgroup>{Array.from({ length: 5 }, (_, index) => <col key={index} style={{ width: '20%' }} />)}</colgroup><thead><tr><th>账单日期 / 编号</th><th>所属网站</th><th>账单金额</th><th>结算状态</th><th>操作</th></tr></thead>
            <tbody>{state.items.map(row => <tr key={row.id}><td><strong>{row.period}</strong><small>#{row.id}</small></td>
              <td><strong>{row.websiteName || '—'}</strong><small>账号：{row.username || '—'}</small><small>{row.websiteUrl || '—'}</small></td>
              <td className="report-amount">{money(row.amount)}</td><td><FinanceStatus result={row.status} statement /></td>
              <td><button className="report-text-button" onClick={() => setDetail({ statement: row })}>计费明细</button></td>
            </tr>)}</tbody></table></div>}
        {!state.items.length && <p className="report-empty">暂无符合条件的记录</p>}
      </>}
      <ReportPagination total={Number(state.total)} page={request.page} loading={state.loading} onPage={page => apply(request.filters, request.tab, page)} />
    </section>
    {detail?.statement && <StatementDetail statement={detail.statement} close={() => setDetail(null)} />}
  </div>;
}
