import { useEffect, useState } from 'react';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { getStatementRecords } from '../../api/reporting.js';
import { businessDate, businessDateTime } from '../../utils.js';
import { DetailFields, DetailSection } from '../../components/DetailFields.jsx';
import { money } from './reporting.js';
import { ReportPagination } from './ReportControls.jsx';

export function FinanceStatus({ result, statement = false }) {
  const success = statement ? result === 'SETTLED' : result === 'CHARGED';
  const label = statement ? { SETTLED: '已结算', PENDING: '待结算' }[result] : { CHARGED: '已计费', SKIPPED_BUDGET: '未扣费' }[result];
  return <span className={'finance-status ' + (success ? 'is-success' : 'is-neutral')}><i />{label || '—'}</span>;
}

export function BillingTable({ rows, admin = false, publisher = false }) {
  return <div className="table-wrap"><table className={'report-data-table finance-record-table' + (admin ? ' finance-record-table--admin' : '')}><colgroup>{(admin ? [13, 17, 14, ...Array(6).fill(56 / 6)] : [17, 20, 19, 8, 20, 16]).map((width, index) => <col key={index} style={{ width: width + '%' }} />)}</colgroup><thead><tr>
    <th>计费时间 / 编号</th><th>广告</th><th>投放位置</th>{admin && <th>广告主</th>}<th className="finance-billing-type">方式</th><th>{publisher ? '本站收益' : '扣费金额'}</th>{admin && <><th>媒体分成</th><th>平台分成</th></>}<th>计费状态</th>
  </tr></thead><tbody>{rows.map(row => <tr key={row.id}>
    <td><time dateTime={row.time}><span>{businessDate(row.time) || '—'}</span><small>{businessDateTime(row.time).split(' ')[1] || '—'} · #{row.id}</small></time></td>
    <td><strong>{row.title || `广告 #${row.adId}`}</strong></td>
    <td>{row.websiteName || '—'}<small>{row.slotTitle || `广告位 #${row.slotId}`}</small></td>
    {admin && <td>{row.advertiserName || '—'}</td>}<td className="finance-billing-type">{row.billingType}</td><td className="report-amount">{money(row.amount)}</td>
    {admin && <><td>{money(row.mediaAmount)}</td><td>{money(row.platformAmount)}</td></>}<td><FinanceStatus result={row.result} /></td>
  </tr>)}</tbody></table></div>;
}

export function StatementDetail({ statement, close }) {
  const [page, setPage] = useState(1);
  const [state, setState] = useState({ loading: true, error: '', items: [], total: 0, amount: 0 });
  const publisher = statement.kind === 'PUBLISHER';
  useEffect(() => {
    let active = true;
    getStatementRecords(statement.id, page).then(data => { if (active) setState({ ...data, loading: false, error: '' }); })
      .catch(error => { if (active) setState({ loading: false, error: error.message, items: [], total: 0, amount: 0 }); });
    return () => { active = false; };
  }, [statement.id, page]);
  function changePage(next) { setPage(next); setState(previous => ({ ...previous, loading: true })); }
  return <BusinessDialog detail className="statement-detail-dialog" label="结算账单明细" title={publisher ? '媒体结算明细' : '广告主账单明细'} close={close}>
    <DetailFields fields={[[ '账单编号', `#${statement.id}`], ['账单日期', businessDate(statement.period)], ['所属网站', statement.websiteName], ['所属账号', statement.username], ['账单金额', money(statement.amount)], ['结算状态', <FinanceStatus result={statement.status} statement />], ['网站网址', statement.websiteUrl, true]]} />
    <DetailSection title={publisher ? '收益明细' : '扣费明细'}>
    {state.error && <p className="error" role="alert">{state.error}</p>}
    {state.loading ? <p className="report-empty" role="status">正在加载账单明细…</p> : !state.error && (state.items.length
      ? <BillingTable rows={state.items} publisher={publisher} />
      : <p className="detail-empty">{publisher ? '暂无收益记录' : '暂无扣费记录'}</p>)}
    {!state.error && Number(state.total) > 10 && <ReportPagination total={Number(state.total)} page={page} onPage={changePage} loading={state.loading} />}
    </DetailSection>
  </BusinessDialog>;
}
