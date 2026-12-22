import { useAd } from '../../../../../shared/ui/useAd.js';
import { advertising } from '../../api/advertising.js';
import { request } from '../../api/request.js';

export default function AdCard({ category = '' }) {
  const { data, ref } = useAd(advertising, request, 'feed', category);
  if (!data) return null;
  function track(event) {
    if (event.nativeEvent.isTrusted && data.deliveryId) advertising.trackClick(data.deliveryId);
  }
  return <a className={"ad-card"} ref={ref} href={data.targetUrl} onClick={track}
    onAuxClick={event => { if (event.button === 1) track(event); }}>
    <img src={data.imageUrl} alt={data.title} />
    <div><small>广告</small><h3>{data.title}</h3><p>{data.description}</p><span>查看商品 ↗</span></div>
  </a>;
}
