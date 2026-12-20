import { useEffect, useState } from 'react';
import { request } from '../api/request.js';

export function useOperationLogs(filters, page) {
  const [data, setData] = useState({ items: [], total: 0 });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    const query = new URLSearchParams({ page, size: 6 });
    for (const [name, value] of Object.entries(filters)) {
      if (value) query.set(name, value);
    }
    request('/admin/operation-logs?' + query).then(result => {
      if (active) setData(result);
    }).catch(error => {
      if (active) setError(error.message);
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [filters, page]);

  return { ...data, error, loading };
}

