import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { request } from '../../api/request.js';

export default function FavoriteButton({ productId }) {
  const { user } = useShopSession();
  const [selection, setSelection] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const location = useLocation();
  const selectionKey = `${user?.id ?? 'guest'}:${productId}`;
  const ready = !user || selection?.key === selectionKey;
  const saved = selection?.key === selectionKey && selection.saved;
  useEffect(() => {
    let live = true;
    if (!user) return;
    request('/favorites/' + productId).then(value => { if (live) setSelection({ key: selectionKey, saved: value }); })
      .catch(failure => { if (live) setError(failure.message); });
    return () => { live = false; };
  }, [productId, user, selectionKey]);
  async function toggle() {
    if (!user) { navigate('/login', { state: { from: location.pathname + location.search } }); return; }
    setBusy(true); setError('');
    try { await request('/favorites/' + productId, { method: saved ? 'DELETE' : 'PUT' }); setSelection({ key: selectionKey, saved: !saved }); }
    catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }
  return <div className="favorite-control"><button className="favorite-button" type="button" aria-pressed={saved}
    disabled={busy || !ready} onClick={toggle}>
    <svg className="favorite-heart" width="19" height="19" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z" />
    </svg><span>{saved ? '已收藏' : '收藏商品'}</span></button>
    {error && <span role="alert">{error}</span>}</div>;
}
