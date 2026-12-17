import { useEffect, useState, useCallback } from 'react';
import { getData, mutate } from '../api/business.js';
export function useResource(path) {
  const [data, D] = useState(null),
    [error, E] = useState('');
  const load = useCallback(async () => {
    try {
      D(await getData(path));
      E('');
    } catch (e) {
      E(e.message);
    }
  }, [path]);
  useEffect(() => {
    let active = true;
    getData(path).then(d => {
      if (active) D(d);
    }).catch(e => {
      if (active) E(e.message);
    });
    return () => {
      active = false;
    };
  }, [path]);
  async function act(body, method) {
    try {
      await mutate(path, body, method);
      await load();
      return true;
    } catch (e) {
      E(e.message);
      return false;
    }
  }
  return {
    data,
    error,
    act
  };
}
