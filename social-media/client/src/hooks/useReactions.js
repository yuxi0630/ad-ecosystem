import { useState } from 'react';
function read(key) {
  try {
    const stored = localStorage.getItem(key);
    const legacy = key === 'social-demo-reactions:demo' ? localStorage.getItem('social-demo-reactions') : null;
    return JSON.parse(stored || legacy || '{}');
  } catch { return {}; }
}
export function useReactions(userId) {
  const key = 'social-demo-reactions:' + userId;
  const [reactions, setReactions] = useState(() => userId ? read(key) : {});
  function toggle(id, kind) {
    if (!userId) return;
    const previous = read(key);
    const next = { ...previous, [id]: { ...previous[id], [kind]: !previous[id]?.[kind] } };
    localStorage.setItem(key, JSON.stringify(next));
    setReactions(next);
  }
  return { reactions, toggle };
}
