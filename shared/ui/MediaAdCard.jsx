import { useState } from 'react';
import { useAd } from './useAd.js';
import './media-ad-card.css';
const positions = { banner: '横幅', sidebar: '侧边栏', feed: '信息流', 'article-comments': '评论区前' };
export default function MediaAdCard({ advertising, slot = 'feed', category = '' }) {
  const { data, ref } = useAd(advertising, slot, category);
  const [failedDelivery, setFailedDelivery] = useState(null);
  const position = positions[slot];
  if (!position || !data?.deliveryId || typeof data.title !== 'string' || !data.title.trim() || !validUrl(data.imageUrl)
      || !validUrl(data.targetUrl) || failedDelivery === data.deliveryId
      || (data.description != null && typeof data.description !== 'string')) return null;
  if (typeof data.slotSize !== 'string' || !/^[1-9]\d{0,3}[×x][1-9]\d{0,3}$/.test(data.slotSize)
      || (data.positionCode || data.slotCode) !== slot) return null;
  const label = position;
  function track(event) {
    if (event.nativeEvent.isTrusted && data?.deliveryId) advertising.trackClick(data.deliveryId);
  }
  return <section className={'media-ad-placement media-ad-placement--' + slot} aria-label={label + '广告位置'} data-slot={slot}>
    <a className="media-ad-content" ref={ref} href={data.targetUrl} onClick={track}
      onAuxClick={event => { if (event.button === 1) track(event); }}>
      <img src={data.imageUrl} alt={data.title} onError={() => setFailedDelivery(data.deliveryId)} />
      <div><small>广告</small><h3>{data.title}</h3><p>{data.description}</p><span>查看商品 ↗</span></div>
    </a>
  </section>;
}

function validUrl(value) {
  if (typeof value !== 'string' || !value.trim()) return false;
  try { return ['http:', 'https:'].includes(new URL(value, window.location.origin).protocol); } catch { return false; }
}
