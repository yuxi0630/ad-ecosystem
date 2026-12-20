import { useEffect, useState } from 'react';
import { request } from '../api/request.js';

export function useResource(path) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!path) return;
    let active = true;
    queueMicrotask(async () => {
      if (!active) return;
      try {
        const result = await request('/' + path);
        if (active) {
          setData(result);
          setError('');
        }
      } catch (error) {
        if (active) setError(error.message);
      }
    });
    return () => { active = false; };
  }, [path]);

  return { data, error };
}
