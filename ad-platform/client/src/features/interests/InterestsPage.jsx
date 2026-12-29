import { useState } from 'react';
import { interestDetail } from '../../api/business.js';
import { useAuth } from '../../hooks/useAuth.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { useBusinessFilters } from '../../hooks/useBusinessFilters.js';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { BusinessFilters, BusinessList } from '../../components/BusinessList.jsx';
import { DetailFields, DetailSection, DetailRecords } from '../../components/DetailFields.jsx';
import { businessDateTime, formatDateTime } from '../../utils.js';
import './interest-details.css';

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

function weights(value) {
  try {
    const parsed = typeof value === 'string' ? JSON.parse(value) : value;
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return [];
    return Object.entries(parsed)
      .map(([title, weight]) => [title, Number(weight)])
      .filter(([, weight]) => Number.isFinite(weight) && weight > 0)
      .sort((a, b) => b[1] - a[1]);
  } catch {
    return [];
  }
}

function InterestSummary({ item }) {
  const tags = weights(item.tags), categories = weights(item.categories);
  const primary = tags.length ? tags : categories;
  if (!primary.length) return <span className="interest-summary-empty">暂无兴趣记录</span>;
  return <div className="interest-summary">
    <div className="interest-summary-tags">{primary.slice(0, 3).map(([title, weight]) =>
      <span key={title}>{title}<em>{(weight * 100).toFixed(1)}%</em></span>)}</div>
    <small>{categories.length > 0 && <>主要分类：{categories.slice(0, 2).map(([title]) => title).join('、')} · </>}共 {tags.length} 个标签</small>
  </div>;
}

function WeightGroup({ title, values = {}, tags = false }) {
  const entries = Object.entries(values).map(([label, weight]) => [label, Number(weight)])
    .filter(([, weight]) => Number.isFinite(weight) && weight > 0).sort((a, b) => b[1] - a[1]);
  return <section className="interest-weight-group"><h4>{title}</h4>
    {entries.length ? <ul className={tags ? 'interest-weights interest-weights--tags' : 'interest-weights'}>{entries.map(([label, weight]) => <li key={label}>
      <div><span>{label}</span><strong>{(weight * 100).toFixed(2)}%</strong></div>
      <span className="interest-weight-track" aria-hidden="true"><i style={{ width: Math.min(100, Math.max(0, weight * 100)) + '%' }} /></span>
    </li>)}</ul> : <p className="detail-empty">暂无兴趣记录</p>}
  </section>;
}

function InterestDetails({ item, profile, sites = [] }) {
  const history = profile?.history || [];
  const browsing = history.filter(row => row.eventType !== 'FAVORITE');
  const favorites = history.filter(row => row.eventType === 'FAVORITE');
  const records = rows => rows.map((row, index) => ({ id: `${row.siteId}:${row.productId}:${row.time}:${index}`, title: `商品 #${row.productId}`, caption: businessDateTime(row.time), fields: [
    ['行为', row.eventType === 'FAVORITE' ? '收藏商品' : '浏览商品'],
    ...(row.eventType === 'FAVORITE' ? [['状态', row.active === false ? '已取消（不计权重）' : '已收藏']] : []),
    ['分类', row.category], ['标签', row.tags?.join('、')],
  ] }));
  return <>
    <DetailFields fields={[[ '档案编号', item.id, true ], ['更新时间', businessDateTime(item.time)], ['关联站点数', sites.length]]} />
    <DetailSection title="兴趣分布"><div className="interest-distribution">
      <WeightGroup title="兴趣分类" values={profile?.weights?.categories} />
      <WeightGroup title="兴趣标签" values={profile?.weights?.tags} tags />
    </div></DetailSection>
    <DetailSection title={`浏览记录（${browsing.length}）`}><DetailRecords records={records(browsing)} empty="暂无浏览记录" /></DetailSection>
    <DetailSection title={`收藏记录（${favorites.length}）`}><DetailRecords records={records(favorites)} empty="暂无收藏记录" /></DetailSection>
  </>;
}
