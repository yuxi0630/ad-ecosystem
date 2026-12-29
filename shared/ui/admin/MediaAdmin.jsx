import { useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import MediaAdminRecords from './MediaAdminRecords.jsx';
import MediaPositionInventory from './MediaPositionInventory.jsx';
import PasswordChangeForm from '../PasswordChangeForm.jsx';
import './media-admin.css';

const sections = [
  ['users', '用户管理'],
  ['content', '内容管理'],
  ['comments', '评论管理'],
  ['positions', '广告位管理'],
  ['security', '账号安全'],
];

/** Layout and section selection; authentication is handled once by MediaAdminGate. */
export default function MediaAdmin({ request, user, theme = 'news' }) {
  const [params] = useSearchParams();
  const { pathname } = useLocation();
  const selected = params.get('section') || (pathname === '/ad-positions' ? 'positions' : 'users');
  const [section, title] = sections.find(([key]) => key === selected) || sections[0];
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const social = theme === 'social';

  async function signOut() {
    setBusy(true);
    setError('');
    try {
      await request('/auth/logout', { method: 'POST' });
      window.location.replace('/');
    } catch (failure) {
      setError(failure.message);
      setBusy(false);
    }
  }

  return <div className={`media-ops media-ops--${theme}`}>
    <aside className="mp-sidebar">
      <Link className="mp-brand" to="/admin"><span className="mp-brand-mark" aria-hidden="true">{social ? '光' : '澄'}</span>{social ? '拾光图文' : '澄明资讯'}</Link>
      <nav className="mp-navigation" aria-label="网站后台导航">{sections.map(([key, label]) =>
        <Link key={key} to={'/admin?section=' + key} aria-current={section === key ? 'page' : undefined}>{label}</Link>)}
      </nav>
    </aside>
    <main className="media-positions">
      <header className="mp-topbar"><span>网站运营后台</span><div className="mp-top-account">
        <span className="mp-account"><span aria-hidden="true">{Array.from(user.username)[0]?.toUpperCase()}</span>{user.username}</span>
        <button type="button" className="mp-signout" disabled={busy} onClick={signOut}>退出登录</button>
      </div></header>
      <div className="mp-content">
        <div className="media-positions-heading"><h1>{title}</h1></div>
        {error && <p role="alert" className="media-position-error">{error}</p>}
        {section === 'positions' ? <MediaPositionInventory request={request} />
          : section === 'security' ? <section className="mp-security">
            <div className="mp-security-account"><h2>管理员账号</h2><p>{user.username}</p></div>
            <PasswordChangeForm request={request} />
          </section>
            : <MediaAdminRecords key={section} section={section} request={request} theme={theme} />}
      </div>
    </main>
  </div>;
}
