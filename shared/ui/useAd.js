import { useEffect, useState, useRef } from 'react';

export function useAd(advertising, request, slot, category) {
  const [data, setData] = useState(null);
  const ref = useRef(null);
  useEffect(() => {
    let active = true;
    advertising.requestAd(slot, category).then(value => {
      if (active) setData(value);
    });
    return () => { active = false; };
  }, [advertising, slot, category]);

  useEffect(() => {
    if (!data?.deliveryId || !ref.current) return;
    request('/auth/csrf').catch(() => {});
    return advertising.trackImpression(ref.current, data.deliveryId);
  }, [advertising, data, request]);

  return { data, ref };
}

