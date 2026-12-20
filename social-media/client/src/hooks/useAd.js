import { useEffect, useState, useRef } from 'react';
import { advertising } from '../api/advertising.js';
import { request } from '../api/request.js';

export function useAd(slot, category) {
  const [data, setData] = useState(null);
  const ref = useRef(null);
  useEffect(() => {
    let active = true;
    const load = () => {
      const promise = advertising.requestAd(slot, category);
      promise.then(value => { if (active) setData(value); });
    };
    load();
    window.addEventListener('ad-consent-change', load);
    return () => {
      active = false;
      window.removeEventListener('ad-consent-change', load);
    };
  }, [slot, category]);

  useEffect(() => {
    if (!data?.deliveryId || !ref.current) return;
    request('/auth/csrf').catch(() => {});
    return advertising.trackImpression(ref.current, data.deliveryId);
  }, [data]);

  return { data, ref };
}

