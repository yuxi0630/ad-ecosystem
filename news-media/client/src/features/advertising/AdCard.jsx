import { useResource } from '../../hooks/useResource.js';
export default function AdCard({
  banner = false
}) {
  const {
    data,
    error
  } = useResource('ad');
  if (error || !data) return <div className="ad-empty">广告位暂空 · 正文浏览不受影响</div>;
  return <a className={'ad-card ' + (banner ? 'banner' : '')} href={(import.meta.env.VITE_SHOP_URL || 'http://localhost:3001') + '/products/' + data.productId}><img src={data.imageUrl} alt={data.title} /><div><small>广告 · Mock 示例 · {data.id}</small><h3>{data.title}</h3><p>{data.description}</p><span>查看商品 ↗</span></div></a>;
}
