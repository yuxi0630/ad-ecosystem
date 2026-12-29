import { useEffect, useState } from 'react';
import { getData } from '../api/business.js';

export function useResource(path, refreshKey) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!path) return;
    let active = true;
    getData(path).then(result => {
      if (active) setData(result);
    }).catch(error => {
      if (active) setError(error.message);
    });
    return () => { active = false; };
  }, [path, refreshKey]);

  return { data, error };
}
