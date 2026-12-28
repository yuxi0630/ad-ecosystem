import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { request } from '../../api/request.js';

export default function ShopFavorites() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(null);
  useEffect(() => { let live = true; request('/favorites').then(data => { if (live) setItems(data); })
    .catch(failure => { if (live) setError(failure.message); }); return () => { live = false; }; }, []);
  async function remove(id) {
    setBusy(id); setError('');
    try { await request('/favorites/' + id, { method: 'DELETE' }); setItems(previous => previous.filter(item => item.id !== id)); }
    catch (failure) { setError(failure.message); }
    finally { setBusy(null); }
  }
  return <section className="shop-favorites">
    <div className="shop-favorites-heading"><h2>我的收藏{items && <span>（{items.length}）</span>}</h2></div>
    {error && <p role="alert">{error}</p>}
    {!items && !error && <p>正在加载…</p>}
    {items?.length === 0 && <div className="shop-favorites-empty"><h3>还没有收藏的商品</h3><Link to="/products">去商城逛逛 →</Link></div>}
    {items?.length > 0 && <div className="shop-favorites-grid">{items.map(item => <article className="shop-favorite-card" key={item.id}>
      {item.status === 'ON_SHELF' ? <Link className="shop-favorite-image" to={'/products/' + item.id} aria-label={'查看' + item.name}>
        <img src={item.imageUrl} alt={item.name} loading="lazy" />
      </Link> : <div className="shop-favorite-image"><img src={item.imageUrl} alt={item.name} loading="lazy" /><span className="shop-favorite-unavailable">已下架</span></div>}
      <div className="shop-favorite-info">
        <h3>{item.status === 'ON_SHELF' ? <Link to={'/products/' + item.id}>{item.name}</Link> : item.name}</h3>
        <div className="shop-favorite-footer"><p className="shop-favorite-price"><span>¥</span>{Number(item.price).toFixed(2)}</p>
          <button type="button" disabled={busy !== null} aria-label={'取消收藏' + item.name} onClick={() => remove(item.id)}>{busy === item.id ? '正在取消…' : '取消收藏'}</button>
        </div>
      </div>
    </article>)}</div>}
  </section>;
}
