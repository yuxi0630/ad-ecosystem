import { useEffect, useRef, useState } from 'react';
import { getData, mutate } from '../api/business.js';

export function useReactions(userId) {
  const [reactions, setReactions] = useState({});
  const [reactionError, setReactionError] = useState('');
  const pending = useRef(false);

  useEffect(() => {
    if (!userId) return;
    let active = true;
    getData('reactions').then(rows => { if (active) setReactions(rows); })
      .catch(error => { if (active) setReactionError(error.message); });
    return () => { active = false; };
  }, [userId]);

  async function toggle(id, kind) {
    if (!userId || pending.current) return;
    pending.current = true;
    setReactionError('');
    try {
      setReactions(await mutate('reactions/' + encodeURIComponent(id), { kind, active: !reactions[id]?.[kind] }, 'PUT'));
    } catch (error) {
      setReactionError(error.message);
    } finally {
      pending.current = false;
    }
  }

  return { reactions, toggle, reactionError };
}
