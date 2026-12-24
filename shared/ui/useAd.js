import { useEffect, useMemo, useState, useRef } from 'react';

export function useAd(advertising, slot, category) {
  const [result, setResult] = useState(null);
  const ref = useRef(null);
  const identity = useMemo(() => ({ advertising, slot, category }), [advertising, slot, category]);
  useEffect(() => {
    const placement = { active: true };
    advertising.requestAd(slot, category, placement).then(value => {
      if (placement.active) setResult({ identity, value });
    }).catch(() => {
      if (placement.active) setResult(null);
    });
    return () => {
      placement.active = false;
      advertising.releaseAd?.(placement);
    };
  }, [advertising, slot, category, identity]);

  const data = result?.identity === identity ? result.value : null;

  useEffect(() => {
    if (!data?.deliveryId || !ref.current) return;
    return advertising.trackImpression(ref.current, data.deliveryId);
  }, [advertising, data]);

  return { data, ref };
}

