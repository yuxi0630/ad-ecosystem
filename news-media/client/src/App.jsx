import MediaAdminGate from '../../../shared/ui/admin/MediaAdminGate.jsx';
import MediaAdmin from '../../../shared/ui/admin/MediaAdmin.jsx';
import CookieConsent from '../../../shared/ui/CookieConsent.jsx';
import { BrowserRouter, Routes, Route, Link, useParams, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import Feed from './features/content/Feed.jsx';
import { advertising } from './api/advertising.js';
import ReaderAccount from './features/account/ReaderAccount.jsx';
import ReaderProfile from './features/account/ReaderProfile.jsx';
import { request } from './api/request.js';
import { useResource } from './hooks/useResource.js';
import PublisherAuthorization from '../../../shared/ui/PublisherAuthorization.jsx';
import './styles.css';
import '../../../shared/ui/field-focus.css';

function Category() {
  const { category } = useParams();
  return <Navigate replace to={'/?category=' + encodeURIComponent(category)} />;
}

function NewsHeader({ user, signOut, loading }) {
  const location = useLocation();
  const navigate = useNavigate();
  const profilePage = location.pathname.replace(/\/$/, '') === '/account';
  const accountPage = ['/login', '/register'].includes(location.pathname.replace(/\/$/, ''));
  const { data: categories } = useResource(accountPage || profilePage ? null : 'content-categories');
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  const onHomepage = location.pathname === '/' && !category && !params.has('q');

  function search(event) {
    event.preventDefault();
    const query = new FormData(event.currentTarget).get('q').trim();
    navigate(query ? '/?q=' + encodeURIComponent(query) : '/');
  }

  return <header className={accountPage || profilePage ? 'news-masthead account-masthead' : 'news-masthead'}>
    <div className="masthead-inner">
      <Link className="brand" to="/">澄明<span>资讯</span></Link>
      {!accountPage && <>
        {!profilePage && <form key={location.search} className="news-search" role="search" onSubmit={search}>
          <input name="q" aria-label="搜索新闻" placeholder="搜索新闻" defaultValue={params.get('q') || ''} />
          <button>搜索</button>
        </form>}
        {!loading && <div className="reader-actions">
          {user ? <><Link className="reader-center-link" to="/account"><span className="reader-nav-avatar" aria-hidden="true">{Array.from(user.username)[0]?.toUpperCase()}</span>个人中心</Link><button className="reader-signout" type="button" onClick={signOut}>
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M9 5H5v14h4M9 12h11m-4-4 4 4-4 4" />
            </svg>
            <span>退出登录</span>
          </button></>
            : <Link to="/login" state={{ from: location.pathname + location.search }}>登录 / 注册</Link>}
        </div>}
      </>}
    </div>
    {!accountPage && !profilePage && <nav className="news-navigation" aria-label="新闻栏目"><div>
      <Link aria-current={onHomepage ? 'page' : undefined} to="/">推荐</Link>
      {categories?.map(name => <Link aria-current={category === name ? 'page' : undefined}
        key={name} to={'/?category=' + encodeURIComponent(name)}>{name}</Link>)}
    </div></nav>}
  </header>;
}

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    request('/auth/session').then(value => {
      if (active) setUser(value.user);
    }).catch(() => {
      // Public pages report their own request failures; an optional session probe
      // must not add a second error banner when the backend is unavailable.
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, []);

  async function signOut() {
    try {
      await request('/auth/logout', { method: 'POST' });
      setUser(null);
      setError('');
    } catch (exception) {
      setError(exception.message);
    }
  }

  return <BrowserRouter><MediaAdminGate request={request} user={user} loading={loading}><Routes>
    <Route path="/admin" element={<MediaAdmin request={request} user={user} />} />
    <Route path="/ad-positions" element={<MediaAdmin request={request} user={user} />} />
    <Route path="/ad-platform" element={<Navigate replace to="/ad-positions" />} />
    <Route path="/publisher-authorization" element={<PublisherAuthorization request={request} />} />
    <Route path="/*" element={<>
    <NewsHeader user={user} signOut={signOut} loading={loading} />
    <main>{error && <p role="alert">{error}</p>}<Routes key={user?.id ?? 'guest'}>
      <Route path="/" element={<Feed />} />
      <Route path="/category/:category" element={<Category />} />
      <Route path="/posts/:id" element={<Feed detail user={user} />} />
      <Route path="/account" element={<ReaderProfile user={user} loading={loading} />} />
      <Route path="/login" element={<ReaderAccount key="login" onLogin={setUser} />} />
      <Route path="/register" element={<ReaderAccount key="register" register onLogin={setUser} />} />
        <Route path="*" element={<p className="empty">页面不存在 <Link to="/">返回首页</Link></p>} />
    </Routes></main><CookieConsent advertising={advertising} accountKey={user?.id ?? 'guest'} /></>} />
  </Routes></MediaAdminGate></BrowserRouter>;
}
