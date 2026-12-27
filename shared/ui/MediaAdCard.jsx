import { useEffect, useRef, useState } from 'react';
import { useAd } from './useAd.js';
import './media-ad-card.css';
const positions = { banner: '横幅', sidebar: '侧边栏', feed: '信息流', 'article-comments': '评论区前' };
export default function MediaAdCard({ advertising, slot = 'feed', category = '' }) {
  const { data: firstAd, ads, ref } = useAd(advertising, slot, category);
  const [failed, setFailed] = useState(() => new Set());
  const [selection, setSelection] = useState({ first: null, index: 0 });
  const [interaction, setInteraction] = useState({ hover: false, focus: false });
  const impressions = useRef(new Set());
  const position = positions[slot];
  const frames = (ads || (firstAd ? [firstAd] : [])).filter(data => validAd(data, slot) && !failed.has(data.deliveryId));
  const first = frames[0]?.deliveryId;
  const count = frames.length;
  const index = selection.first === first ? selection.index % Math.max(1, count) : 0;
  const data = frames[index];
  const paused = interaction.hover || interaction.focus;

  useEffect(() => {
    if (!data?.deliveryId || !ref?.current || impressions.current.has(data.deliveryId)) return;
    return advertising.trackImpression(ref.current, data.deliveryId, () => impressions.current.add(data.deliveryId));
  }, [advertising, data, ref]);

  useEffect(() => {
    if (count < 2) return;
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
    let timer;
    function update() {
      clearInterval(timer);
      if (paused || document.visibilityState !== 'visible' || reducedMotion.matches) return;
      timer = setInterval(() => setSelection(previous => ({ first,
        index: ((previous.first === first ? previous.index : 0) + 1) % count })), 5000);
    }
    update();
    document.addEventListener('visibilitychange', update);
    reducedMotion.addEventListener('change', update);
    return () => {
      clearInterval(timer);
      document.removeEventListener('visibilitychange', update);
      reducedMotion.removeEventListener('change', update);
    };
  }, [first, count, paused]);

  if (!position || !data) return null;
  const label = position;
  function track(event) {
    if (event.nativeEvent.isTrusted && data?.deliveryId) advertising.trackClick(data.deliveryId);
  }
  return <section className={'media-ad-placement media-ad-placement--' + slot} aria-label={label + '广告位置'} data-slot={slot}
    aria-roledescription={count > 1 ? '轮播' : undefined}
    onMouseEnter={() => setInteraction(previous => ({ ...previous, hover: true }))}
    onMouseLeave={() => setInteraction(previous => ({ ...previous, hover: false }))}
    onFocus={() => setInteraction(previous => ({ ...previous, focus: true }))}
    onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) setInteraction(previous => ({ ...previous, focus: false })); }}>
    <a key={data.deliveryId} className="media-ad-content" ref={ref} href={data.targetUrl} onClick={track}
      onAuxClick={event => { if (event.button === 1) track(event); }}>
      <img src={data.imageUrl} alt={data.title} onError={() => setFailed(previous => new Set([...previous, data.deliveryId]))} />
      <div><small>广告</small><h3>{data.title}</h3><p>{data.description}</p><span>查看商品 ↗</span></div>
    </a>

  </section>;
}

function validAd(data, slot) {
  return data?.deliveryId && typeof data.title === 'string' && data.title.trim() && validUrl(data.imageUrl)
    && validUrl(data.targetUrl) && (data.description == null || typeof data.description === 'string')
    && typeof data.slotSize === 'string' && /^[1-9]\d{0,3}[×x][1-9]\d{0,3}$/.test(data.slotSize)
    && (data.positionCode || data.slotCode) === slot;
}

function validUrl(value) {
  if (typeof value !== 'string' || !value.trim()) return false;
  try { return ['http:', 'https:'].includes(new URL(value, window.location.origin).protocol); } catch { return false; }
}
