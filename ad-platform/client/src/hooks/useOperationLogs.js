import { useEffect, useState } from 'react';
import { request } from '../api/request.js';

export function useOperationLogs(filters, page) {
  const [data, setData] = useState({ items: [], total: 0, error: '', filters: null, page: null });
  const loading = data.filters !== filters || data.page !== page;

  useEffect(() => {
    let active = true;
    const query = new URLSearchParams({ page, size: 6 });
    for (const [name, value] of Object.entries(filters)) {
      if (value) query.set(name, value);
    }
    request('/admin/operation-logs?' + query).then(result => {
      if (active) setData({ ...result, error: '', filters, page });
    }).catch(error => {
      if (active) setData({ items: [], total: 0, error: error.message, filters, page });
    });
    return () => { active = false; };
  }, [filters, page]);

  return { items: loading ? [] : data.items, total: data.total, error: loading ? '' : data.error, loading };
}

