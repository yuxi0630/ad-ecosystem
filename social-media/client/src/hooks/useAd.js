import { useEffect, useState, useRef } from 'react';
import { advertising } from '../api/advertising.js';
import { request } from '../api/request.js';

export function useAd(slot, category) {
  const [data, setData] = useState(null);
  const ref = useRef(null);
  useEffect(() => {
    let active = true;
    advertising.requestAd(slot, category).then(value => {
      if (active) setData(value);
    });
    return () => { active = false; };
  }, [slot, category]);

  useEffect(() => {
    if (!data?.deliveryId || !ref.current) return;
    request('/auth/csrf').catch(() => {});
    return advertising.trackImpression(ref.current, data.deliveryId);
  }, [data]);

  return { data, ref };
}

