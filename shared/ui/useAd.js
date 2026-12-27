import { useEffect, useMemo, useState, useRef } from 'react';
import { usePersonalization } from './usePersonalization.js';

export function useAd(advertising, slot, category) {
  const [result, setResult] = useState(null);
  const ref = useRef(null);
  const preference = usePersonalization(advertising);
  const identity = useMemo(() => ({ advertising, slot, category, preference }), [advertising, slot, category, preference]);
  useEffect(() => {
    const placements = Array.from({ length: 3 }, () => ({ active: true }));
    const ads = [];
    let timer;
    async function load(index) {
      const value = await advertising.requestAd(slot, category, placements[index]).catch(() => null);
      if (!placements[index].active || !value) return false;
      ads.push(value);
      setResult({ identity, ads: [...ads] });
      return true;
    }
    load(0).then(available => {
      if (!available || !placements[0].active) return;
      // Let other positions reserve their first ad before adding carousel slides.
      timer = setTimeout(async () => {
        for (let index = 1; index < placements.length; index++) {
          if (!placements[index].active || !await load(index)) break;
        }
      }, 0);
    });
    return () => {
      clearTimeout(timer);
      for (const placement of placements) {
        placement.active = false;
        advertising.releaseAd?.(placement);
      }
    };
  }, [advertising, slot, category, identity]);

  const ads = result?.identity === identity ? result.ads : [];
  return { data: ads[0] || null, ads, ref };
}

