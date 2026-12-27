import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { labels } from '../../constants.js';
import Badge from '../../components/Badge.jsx';
import { dateInputValue } from '../../utils.js';
import AdDetails from './AdDetails.jsx';
import AdEditor from './AdEditor.jsx';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { BusinessFilters, BusinessList } from '../../components/BusinessList.jsx';
import { useBusinessFilters } from '../../hooks/useBusinessFilters.js';

const columns = [
  { key: 'auditStatus', title: '审核状态', options: { DRAFT: '草稿', PENDING: labels.PENDING, APPROVED: labels.APPROVED, REJECTED: labels.REJECTED } },
  { key: 'deliveryStatus', title: '投放状态', options: { INACTIVE: '未投放', ACTIVE: '投放中', PAUSED: '已暂停', FINISHED: '已结束', BUDGET_EXHAUSTED: '预算耗尽' } },
];

export default function AdsPage() {
  const { user } = useAuth();
  const admin = user.role === 'ADMIN';
  const { rows, error, visibleError, loading, act } = useBusiness('ads', user.role);
  const [params] = useSearchParams();
  const filters = useBusinessFilters({ statuses: { auditStatus: params.get('auditStatus') || '' }, query: params.get('adId') ? '#' + params.get('adId') : '' });
  const exactAd = params.get('adId');
  const source = exactAd && filters.query === '#' + exactAd ? rows.filter(row => String(row.id) === exactAd) : rows;
  const listing = filters.filter(source, columns, row => dateInputValue(row.startTime),
    row => [row.title, '#' + row.id, ...(admin ? [row.applicantWebsite, row.advertiserUsername, row.applicantWebsiteUrl] : [])].join(' '));
  const [edit, setEdit] = useState(null);
  const [detail, setDetail] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  function closeEditor() {
    setEdit(null);
  }

  async function run(ad, action) {
    if (await act(ad, false, action)) closeEditor();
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
      empty={!admin && !error && !rows.length ? '暂无广告。请选择已上架商品创建广告。' : undefined}>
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
            {ad.applicantWebsiteUrl && <small>{ad.applicantWebsiteUrl}</small>}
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
            {!admin && <button className="danger" onClick={() => { setDeleteError(''); setDetail({ ad, remove: true }); }}>删除</button>}
          </div></td>
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {edit && <AdEditor key={edit.id} ad={edit} error={visibleError} save={run} close={closeEditor} />}
    {detail && <BusinessDialog detail={!detail.remove} label={detail.remove ? '删除广告' : '广告详情'} title={detail.remove ? '删除广告' : '广告详情'} close={() => { if (!deleting) setDetail(null); }}>
      {detail.remove ? <>
        <p>确认删除“{detail.ad.title}”？删除后广告将从投放列表移除，并停止后续投放。已有统计及结算记录会保留。</p>
        {deleteError && <p className="error" role="alert">{deleteError}</p>}
        <div className="actions"><button className="danger" disabled={deleting} onClick={async () => {
          setDeleting(true); setDeleteError('');
          const removed = await act(detail.ad, true);
          setDeleting(false);
          if (removed) setDetail(null); else setDeleteError('删除失败，请检查页面提示后重试。');
        }}>{deleting ? '正在删除…' : '确认删除'}</button><button className="secondary" disabled={deleting} onClick={() => setDetail(null)}>取消</button></div>
      </> : <>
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
      </>}
    </BusinessDialog>}
  </>;
}
