import PasswordChangeForm from '../../../../../shared/ui/PasswordChangeForm.jsx';
import { request } from '../../api/request.js';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import './shop-profile.css';
import ShopFavorites from './ShopFavorites.jsx';

export default function ShopProfile() {
  const { user, update } = useShopSession();
  const [tab, setTab] = useState('profile');
  const [editing, setEditing] = useState(false);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  async function save(event) {
    event.preventDefault();
    const nickname = new FormData(event.currentTarget).get('nickname').trim();
    if (!nickname) { setError('请输入昵称'); return; }
    setPending(true); setError(''); setNotice('');
    try { await update({ nickname }); setEditing(false); setNotice('资料已保存'); }
    catch (exception) { setError(exception.message); }
    finally { setPending(false); }
  }
  return <div className="shop-profile">
    <Link className="shop-profile-back" to="/">← 返回商城首页</Link>
    <div className="shop-profile-layout">
      <aside className="shop-profile-summary">
        <div className="shop-profile-identity"><span className="shop-profile-avatar" aria-hidden="true">{Array.from(user.nickname || user.username)[0]?.toUpperCase()}</span>
          <div><h1>{user.nickname || user.username}</h1><p>@{user.username}</p></div></div>
        <p className="shop-profile-role">{user.role === 'MERCHANT' ? '商城运营者' : '商城会员'}</p>
        <nav className="shop-profile-tabs" aria-label="个人中心栏目"><button aria-pressed={tab === 'profile'} onClick={() => setTab('profile')}>基本资料</button><button aria-pressed={tab === 'favorites'} onClick={() => setTab('favorites')}>我的收藏</button><button aria-pressed={tab === 'security'} onClick={() => setTab('security')}>账号安全</button></nav>
        {user.role === 'MERCHANT' && <Link to="/merchant">商城运营后台 →</Link>}
      </aside>
      <section className="shop-profile-content" aria-label="个人中心">
        {tab === 'favorites' ? <ShopFavorites /> : tab === 'security' ? <PasswordChangeForm request={request} /> : <>
        <header><h2 id="shop-profile-title">基本资料</h2>{!editing && <button type="button" onClick={() => { setEditing(true); setNotice(''); }}>编辑资料</button>}</header>
        <dl><div><dt>用户名</dt><dd>{user.username}</dd></div><div><dt>账号类型</dt><dd>{user.role === 'MERCHANT' ? '商城运营者' : '商城会员'}</dd></div></dl>
        {editing ? <form onSubmit={save}><label>昵称<input name="nickname" defaultValue={user.nickname} required maxLength={80} autoComplete="nickname" /></label>
          {error && <p className="shop-profile-error" role="alert">{error}</p>}
          <div className="shop-profile-buttons"><button type="button" disabled={pending} onClick={() => { setEditing(false); setError(''); }}>取消</button><button disabled={pending}>{pending ? '保存中…' : '保存资料'}</button></div>
        </form> : <dl><div><dt>昵称</dt><dd>{user.nickname || user.username}</dd></div></dl>}
        {notice && <p className="shop-profile-notice" role="status">{notice}</p>}
        </>}
      </section>
    </div>
  </div>;
}
