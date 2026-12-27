import './news-like.css';
import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { request } from '../../api/request.js';

export default function NewsLikeButton({ articleId, user }) {
  const [state, setState] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const location = useLocation(), navigate = useNavigate();
  useEffect(() => {
    let active = true;
    request('/articles/' + articleId + '/like').then(value => { if (active) setState(value); })
      .catch(exception => { if (active) setError(exception.message); });
    return () => { active = false; };
  }, [articleId, user?.id]);
  async function toggle() {
    if (!user) { navigate('/login', { state: { from: location.pathname + location.search } }); return; }
    if (!state || busy) return;
    setBusy(true); setError('');
    try { setState(await request('/articles/' + articleId + '/like', { method: 'PUT', body: { liked: !state.liked } })); }
    catch (exception) { setError(exception.message); }
    finally { setBusy(false); }
  }
  return <div className="news-like-actions"><button type="button" aria-pressed={Boolean(state?.liked)} disabled={busy || (!state && !!user)} onClick={toggle}>
    <svg width="18" height="18" viewBox="0 0 24 24" fill={state?.liked ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="1.6" aria-hidden="true"><path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z" /></svg>
    {state?.liked ? '已点赞' : '点赞'}{state && state.count > 0 && <span>{state.count}</span>}
  </button>{error && <span role="alert">{error}</span>}</div>;
}
