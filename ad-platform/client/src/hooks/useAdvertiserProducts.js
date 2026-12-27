import { useEffect, useState } from 'react';
import { listAdvertiserProducts } from '../api/business.js';

export function useAdvertiserProducts(enabled = true) {
  const [products, setProducts] = useState([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(enabled);
  useEffect(() => {
    if (!enabled) return;
    let active = true;
    let refreshing = false;
    async function refresh() {
      if (refreshing) return;
      refreshing = true;
      try {
        const rows = await listAdvertiserProducts();
        if (active) { setProducts(rows); setError(''); }
      } catch (failure) {
        if (active) setError(failure.message);
      } finally {
        refreshing = false;
        if (active) {
          setLoading(false);
        }
      }
    }
    refresh();
    window.addEventListener('focus', refresh);
    return () => { active = false; window.removeEventListener('focus', refresh); };
  }, [enabled]);
  return { products, error, loading };
}
