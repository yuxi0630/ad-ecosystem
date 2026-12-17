import { useEffect, useState } from 'react';
import { listBusiness, saveBusiness, deleteBusiness } from '../api/business.js';
export function useBusiness(kind) {
  const [rows, setRows] = useState([]),
    [error, setError] = useState(''),
    [loading, setLoading] = useState(true);
  useEffect(() => {
    if (!kind) return;
    let active = true;
    listBusiness(kind).then(r => {
      if (active) setRows(r);
    }).catch(e => {
      if (active) setError(e.message);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => {
      active = false;
    };
  }, [kind]);
  async function act(body, remove = false) {
    setError('');
    try {
      if (remove) await deleteBusiness(kind, body.id);else await saveBusiness(kind, body);
      setRows(await listBusiness(kind));
      return true;
    } catch (e) {
      setError(e.message);
      return false;
    }
  }
  return {
    rows,
    error,
    loading,
    act
  };
}
