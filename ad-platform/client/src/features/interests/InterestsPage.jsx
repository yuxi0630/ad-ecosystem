import { useState } from 'react';
import { interestDetail } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { useBusinessFilters } from '../../hooks/useBusinessFilters.js';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { BusinessFilters, BusinessList } from '../../components/BusinessList.jsx';
import { formatDateTime } from '../../utils.js';
import InterestDetails from './InterestDetails.jsx';
import InterestSummary from './InterestSummary.jsx';

export default function InterestsPage() {
  const { user } = useAuth();
  const filters = useBusinessFilters();
  const { rows, visibleError, loading, act } = useBusiness('interests', user.role);
  const listing = filters.filter(rows, [], row => (row.time || '').slice(0, 10));
  const [detail, setDetail] = useState(null);
  const [detailError, setDetailError] = useState('');
  async function openDetail(row) {
    setDetailError('');
    try {
      const { sites, profile } = await interestDetail(row.id);
      setDetail({ item: row, profile, sites });
    } catch (error) { setDetailError(error.message); }
  }
  return <>
    <div className="page-heading"><h1>用户兴趣档案</h1></div>
    {(visibleError || detailError) && <p className="error" role="alert">{visibleError || detailError}</p>}
    <BusinessFilters filters={filters} columns={[]} rows={rows} />
    <BusinessList listing={listing} loading={loading}>
      <table className="business-table business-table--interests">
        <thead><tr><th scope="col">名称 / 标识</th><th scope="col" className="business-information">兴趣概览</th><th scope="col" className="business-operations">操作</th></tr></thead>
        <tbody>{listing.visibleRows.map(row => <tr key={row.id}>
          <td><strong>{row.title}</strong><small>#{row.id}</small><small>更新于 {formatDateTime(row.time)}</small></td>
          <td><InterestSummary item={row} /></td>
          <td className="business-operations"><div className="actions">
            <button className="secondary" onClick={() => openDetail(row)}>详情</button>
            <button className="secondary" onClick={() => act(row)}>重新计算</button>
            <button className="danger" onClick={() => setDetail({ item: row, clear: true })}>清除档案</button>
          </div></td>
        </tr>)}</tbody>
      </table>
    </BusinessList>
    {detail && <BusinessDialog detail label="业务详情" title="兴趣档案" close={() => setDetail(null)}>
      <InterestDetails item={detail.item} profile={detail.profile} sites={detail.sites} />
      {detail.clear && <button className="danger" onClick={async () => { if (await act(detail.item, true)) setDetail(null); }}>确认清除档案</button>}
    </BusinessDialog>}
  </>;
}
