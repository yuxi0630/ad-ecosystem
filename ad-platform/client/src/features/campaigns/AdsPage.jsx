import { useState } from 'react';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { labels } from '../../constants.js';
import Badge from '../../components/Badge.jsx';
import { dateInputValue } from '../../utils.js';
import AdDetails from './AdDetails.jsx';
import AdEditor from './AdEditor.jsx';
import { BusinessDialog, BusinessFilters, BusinessList } from './BusinessList.jsx';
import { useBusinessFilters } from './useBusinessFilters.js';

const columns = [
  { key: 'auditStatus', title: '审核状态', options: { DRAFT: '草稿', PENDING: labels.PENDING, APPROVED: labels.APPROVED, REJECTED: labels.REJECTED } },
  { key: 'deliveryStatus', title: '投放状态', options: { INACTIVE: '未投放', ACTIVE: '投放中', PAUSED: '已暂停', FINISHED: '已结束', BUDGET_EXHAUSTED: '预算耗尽' } },
];

export default function AdsPage() {
  const { user } = useAuth();
  const admin = user.role === 'ADMIN';
  const { rows, error, visibleError, loading, act } = useBusiness('ads', user.role);
  const filters = useBusinessFilters();
  const listing = filters.filter(rows, columns, row => dateInputValue(row.startTime),
    admin ? row => [row.title, '#' + row.id, row.applicantWebsite, row.advertiserUsername].join(' ') : undefined);
  const [edit, setEdit] = useState(null);
  const [detail, setDetail] = useState(null);

  async function run(ad, action) {
    if (await act(ad, false, action)) setEdit(null);
  }

  function changeDelivery(ad) {
    if (ad.auditStatus !== 'APPROVED') return run({ ...ad, auditStatus: 'PENDING' }, 'submit');
    const deliveryStatus = ad.deliveryStatus === 'ACTIVE' ? 'PAUSED' : 'ACTIVE';
    return run({ ...ad, deliveryStatus }, 'delivery');
  }

  return <>
    <div className="page-heading"><h1>{admin ? '广告管理' : '投放管理'}</h1></div>
    {visibleError && <p className="error" role="alert">{visibleError}</p>}
    <BusinessFilters filters={filters} columns={columns} rows={rows}
      placeholder={admin ? '搜索广告、申请网站或账号' : undefined} />
    <BusinessList listing={listing} loading={loading}
      empty={!admin && !error && !rows.length ? '暂无广告。商城提交的广告会显示在这里。' : undefined}>
      <table className={'business-table business-table--ads' + (admin ? ' business-table--ad-review' : '')}>
        <thead><tr>
          <th scope="col">{admin ? '广告' : '名称 / 标识'}</th>
          {admin && <th scope="col">申请网站 / 账号</th>}
          <th scope="col" className="business-information">{admin ? '计费 / 总预算' : '消耗 / 总预算'}</th>
          {columns.map(({ key, title }) => <th key={key} scope="col" className="business-status">{title}</th>)}
          <th scope="col" className="business-operations">操作</th>
        </tr></thead>
        <tbody>{listing.visibleRows.map(ad => <tr key={ad.id}>
          <td><strong>{ad.title}</strong><small>#{ad.id}</small></td>
          {admin && <td>
            <strong>{ad.applicantWebsite || (ad.advertiserId ? '会员 #' + ad.advertiserId : '—')}</strong>
            {ad.advertiserUsername && <small>{ad.advertiserUsername}</small>}
          </td>}
          <td>{admin ? ad.billingType + ' · ¥' + ad.totalBudget
            : <><strong>¥{ad.spentAmount} / ¥{ad.totalBudget}</strong><small>{ad.billingType}</small></>}</td>
          {columns.map(({ key, options }) => <td key={key} className="business-status">
            {ad[key] ? <Badge value={ad[key]} label={options[ad[key]] || ad[key]} plain={admin} /> : '—'}
          </td>)}
          <td className="business-operations"><div className="actions">
            <button className="secondary" onClick={() => setDetail({ ad })}>详情</button>
            {admin && ad.auditStatus === 'PENDING' && <>
              <button onClick={() => run({ ...ad, auditStatus: 'APPROVED' })}>通过</button>
              <button className="secondary" onClick={() => setDetail({ ad, reject: true })}>驳回</button>
            </>}
            {!admin && ad.auditStatus !== 'PENDING' && <button className="secondary" onClick={() => setEdit(ad)}>编辑</button>}
            {!admin && ['APPROVED', 'DRAFT', 'REJECTED'].includes(ad.auditStatus) && <button onClick={() => changeDelivery(ad)}>
              {ad.auditStatus === 'APPROVED' ? ad.deliveryStatus === 'ACTIVE' ? '暂停' : '启动投放' : '提交审核'}
            </button>}
          </div></td>
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && <AdEditor ad={edit} error={visibleError} save={run} close={() => setEdit(null)} />}
    {detail && <BusinessDialog label="广告详情" title={detail.ad.title} close={() => setDetail(null)}>
      <AdDetails ad={detail.ad} admin={admin} auditLabel={columns[0].options[detail.ad.auditStatus]}
        deliveryLabel={columns[1].options[detail.ad.deliveryStatus]} />
      {detail.reject && <form onSubmit={async event => {
        event.preventDefault();
        const reason = new FormData(event.currentTarget).get('reason');
        await run({ ...detail.ad, auditStatus: 'REJECTED', reason });
        setDetail(null);
      }}>
        <label>驳回原因<textarea name="reason" required /></label><button>确认驳回</button>
      </form>}
    </BusinessDialog>}
  </>;
}
