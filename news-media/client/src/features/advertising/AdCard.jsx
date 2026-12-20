import { useAd } from '../../hooks/useAd.js';
import { advertising } from '../../api/advertising.js';

export default function AdCard({ banner = false, category = '' }) {
  const { data, ref } = useAd(banner ? 'banner' : 'sidebar', category);
  if (!data) return <div className="ad-empty">广告位暂空</div>;
  function track(event) {
    if (event.nativeEvent.isTrusted && data.deliveryId) advertising.trackClick(data.deliveryId);
  }
  return <a className={'ad-card ' + (banner ? 'banner' : '')} ref={ref} href={data.targetUrl} onClick={track}
    onAuxClick={event => { if (event.button === 1) track(event); }}>
    <img src={data.imageUrl} alt={data.title} />
    <div><small>广告</small><h3>{data.title}</h3><p>{data.description}</p><span>查看商品 ↗</span></div>
  </a>;
}
