import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useSearchParams } from 'react-router-dom';
import PasswordChangeForm from './PasswordChangeForm.jsx';
import './media-positions.css';

function useAdministrator(request, user) {
  const [allowed, setAllowed] = useState(null);
  useEffect(() => {
    if (!user) return;
    let active = true;
    request('/ad-platform/authorization').then(value => { if (active) setAllowed({ user, yes: value.isAdministrator }); }).catch(() => {});
    return () => { active = false; };
  }, [request, user]);
  return user && allowed?.user === user ? allowed.yes : null;
}

export function MediaAccountEntry({ request, user, children }) {
  const administrator = useAdministrator(request, user);
  if (!user) return children;
  return administrator === true ? <Link className="media-admin-entry" to="/ad-positions"><span aria-hidden="true">▦</span>网站后台</Link> : administrator === false ? children : null;
}

export function MediaReaderArea({ request, user, children }) {
  const administrator = useAdministrator(request, user);
  if (administrator === true) return <Navigate replace to="/ad-positions?section=security" />;
  return !user || administrator === false ? children : <p className="empty">正在确认账号…</p>;
}

export default function MediaPositions({ request, theme = 'news' }) {
  const [params] = useSearchParams();
  const security = params.get('section') === 'security';
  const [data, setData] = useState(null);
  const changing = useRef(false);
  const [changingCode, setChangingCode] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [account, setAccount] = useState(null);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const social = theme === 'social';
  async function signOut() {
    setBusy(true); setError('');
    try { await request('/auth/logout', { method: 'POST' }); window.location.replace('/'); }
    catch (failure) { setError(failure.message); setBusy(false); }
  }
  useEffect(() => {
    let active = true;
    Promise.all([request('/ad-positions'), request('/ad-platform/authorization')]).then(([value, identity]) => { if (active) { setData(value); setAccount(identity); } }).catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request]);
  const mounts = data?.mounts || [];
  const positions = data?.positions || [];
  async function changeAvailability(position) {
    if (changing.current) return;
    changing.current = true; setChangingCode(position.positionCode);
    setBusy(true); setError('');
    const nextStatus = position.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    try {
      await request('/ad-positions/' + position.positionCode, { method: 'PUT', body: {
        name: position.name, mountPoint: position.mountPoint, format: position.format, status: nextStatus,
      } });
      setData(current => ({ ...current, positions: current.positions.map(item => item.positionCode === position.positionCode ? { ...item, status: nextStatus } : item) }));
    } catch (failure) { setError(failure.message); }
    finally { changing.current = false; setChangingCode(null); setBusy(false); }
  }
  const visible = positions.filter(p => (!status || p.status === status) && [p.name, mounts.find(m => m.code === p.mountPoint)?.name].join(' ').toLowerCase().includes(query.trim().toLowerCase()));
  return <div className={`media-ops media-ops--${theme}`}>
    <aside className="mp-sidebar"><Link className="mp-brand" to="/"><span className="mp-brand-mark" aria-hidden="true">{social ? '光' : '澄'}</span>{social ? '拾光图文' : '澄明资讯'}</Link>
      <nav className="mp-navigation" aria-label="网站后台导航"><Link to="/ad-positions" aria-current={!security ? 'page' : undefined}><span aria-hidden="true">▦</span>广告位管理</Link><Link to="/ad-positions?section=security" aria-current={security ? 'page' : undefined}><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" aria-hidden="true"><path d="m12 3 8 3v6c0 5-8 9-8 9s-8-4-8-9V6z" /><path d="m8 12 3 3 5-6" /></svg>账号安全</Link></nav>
      <Link className="mp-back" to="/"><span aria-hidden="true">←</span> 返回{social ? '拾光' : '资讯首页'}</Link></aside>
    <main className="media-positions"><header className="mp-topbar"><span>网站运营后台</span>{account?.isAdministrator && <div className="mp-top-account"><span className="mp-account"><span aria-hidden="true">{Array.from(account.username)[0]?.toUpperCase()}</span>{account.username}</span><button type="button" className="mp-signout" disabled={busy} onClick={signOut}>退出登录</button></div>}</header>
    <div className="mp-content"><div className="media-positions-heading"><div><h1>{security ? '账号安全' : '广告位管理'}</h1></div>
    </div>
    {error && <p role="alert" className="media-position-error">{error} {!data && <Link to="/login" state={{ from: '/ad-positions' }}>管理员登录</Link>}</p>}
    {!data && !error && <p role="status">正在加载预留位置…</p>}

    {security ? data && <section className="mp-security"><div className="mp-security-account"><h2>管理员账号</h2><p>{account?.username}</p></div><PasswordChangeForm request={request} /></section> : <><section className="mp-inventory" aria-label="预留广告位置"><div className="mp-toolbar"><label className="mp-search"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><circle cx="10.5" cy="10.5" r="6.5" /><path d="m16 16 4 4" /></svg><input aria-label="搜索位置" placeholder="搜索位置名称" value={query} onChange={e => setQuery(e.target.value)} /></label><select aria-label="筛选位置状态" value={status} onChange={e => setStatus(e.target.value)}><option value="">全部状态</option><option value="ACTIVE">可用</option><option value="DISABLED">不可用</option></select></div>
      <div className="mp-table-scroll"><table><thead><tr><th>位置名称</th><th>页面位置</th><th>广告形式</th><th>预设尺寸</th><th>状态</th><th>操作</th></tr></thead><tbody>{visible.map(p => <tr key={p.positionCode}><td><strong>{p.name}</strong></td><td>{mounts.find(m => m.code === p.mountPoint)?.name || p.mountPoint}</td><td>{p.format}</td><td className="mp-dimensions">{p.size.replace('×', ' × ')}<small>px</small></td><td><span className="mp-status" data-state={p.status}>{p.status === 'ACTIVE' ? '可用' : '不可用'}</span></td><td><button className="mp-edit" disabled={busy} onClick={() => changeAvailability(p)}>{changingCode === p.positionCode ? '处理中…' : p.status === 'ACTIVE' ? '设为不可用' : '设为可用'}</button></td></tr>)}</tbody></table></div>
      {!visible.length && <p className="mp-empty">{!data && !error ? '正在加载位置…' : query || status ? '没有符合条件的位置' : '暂无预留位置'}</p>}
      <footer className="mp-inventory-footer"><span>共 {visible.length} 个位置</span></footer></section>
    </>}
    </div></main>
  </div>;
}
