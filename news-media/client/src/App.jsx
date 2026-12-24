import { BrowserRouter, Routes, Route, Link, useParams, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import Feed from './features/content/Feed.jsx';
import { advertising } from './api/advertising.js';
import ReaderAccount from './features/account/ReaderAccount.jsx';
import { request } from './api/request.js';
import { useResource } from './hooks/useResource.js';
import MediaAdConnection from '../../../shared/ui/MediaAdConnection.jsx';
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
  const accountPage = ['/login', '/register'].includes(location.pathname.replace(/\/$/, ''));
  const { data: categories } = useResource(accountPage ? null : 'content-categories');
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  const onHomepage = location.pathname === '/' && !category && !params.has('q');

  function search(event) {
    event.preventDefault();
    const query = new FormData(event.currentTarget).get('q').trim();
    navigate(query ? '/?q=' + encodeURIComponent(query) : '/');
  }

  return <header className={accountPage ? 'news-masthead account-masthead' : 'news-masthead'}>
    <div className="masthead-inner">
      <Link className="brand" to="/">澄明<span>资讯</span></Link>
      {!accountPage && <>
        <form key={location.search} className="news-search" role="search" onSubmit={search}>
          <input name="q" aria-label="搜索新闻" placeholder="搜索新闻" defaultValue={params.get('q') || ''} />
          <button>搜索</button>
        </form>
        {!loading && <div className="reader-actions">
          {user ? <button type="button" onClick={signOut}>退出登录</button>
            : <Link to="/login" state={{ from: location.pathname + location.search }}>登录 / 注册</Link>}
        </div>}
      </>}
    </div>
    {!accountPage && <nav className="news-navigation" aria-label="新闻栏目"><div>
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
    if (!['/ad-platform', '/publisher-authorization'].includes(window.location.pathname)) advertising.initializePersonalization();
  }, []);

  useEffect(() => {
    let active = true;
    request('/auth/session').then(value => {
      if (active) setUser(value.user);
    }).catch(exception => {
      if (active && exception.status !== 401) setError(exception.message);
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

  return <BrowserRouter><Routes>
    <Route path="/ad-platform" element={<MediaAdConnection request={request} />} />
    <Route path="/publisher-authorization" element={<PublisherAuthorization request={request} />} />
    <Route path="/*" element={<>
    <NewsHeader user={user} signOut={signOut} loading={loading} />
    <main>{error && <p role="alert">{error}</p>}<Routes key={user?.id ?? 'guest'}>
      <Route path="/" element={<Feed />} />
      <Route path="/category/:category" element={<Category />} />
      <Route path="/posts/:id" element={<Feed detail user={user} />} />
      <Route path="/login" element={<ReaderAccount key="login" onLogin={setUser} />} />
      <Route path="/register" element={<ReaderAccount key="register" register onLogin={setUser} />} />
        <Route path="*" element={<p className="empty">页面不存在 <Link to="/">返回首页</Link></p>} />
    </Routes></main></>} />
  </Routes></BrowserRouter>;
}
