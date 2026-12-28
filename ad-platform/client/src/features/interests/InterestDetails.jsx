import { DetailFields, DetailSection, DetailRecords } from '../../components/DetailFields.jsx';
import { businessDateTime } from '../../utils.js';
import './interest-details.css';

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

export default function InterestDetails({ item, profile, sites = [] }) {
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
