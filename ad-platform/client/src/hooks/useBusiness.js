import { useEffect, useState } from 'react';
import { listBusiness, saveBusiness, deleteBusiness } from '../api/business.js';
export function useBusiness(kind, role, from, to) {
  const [rows, setRows] = useState([]),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(true);
  useEffect(() => {
    if (!kind) return;
    let active = true;
    listBusiness(kind, role, from, to).then(r => {
      if (active) setRows(r);
    }).catch(e => {
      if (active) setError(e.message);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => {
      active = false;
    };
  }, [kind, role, from, to]);
  async function act(body, remove = false, action) {
    setError('');
    try {
      if (remove) await deleteBusiness(body.id);else await saveBusiness(kind, body, role, action);
      setRows(await listBusiness(kind, role, from, to));
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }
  return {
    rows,
    error,
    visibleError: kind === 'ads' && role === 'ADVERTISER' && error === '广告投放商须审核通过并启用' ? '' : error,
    loading,
    act
  };
}
