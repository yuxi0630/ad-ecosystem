import MediaAdminGate from '../../../shared/ui/admin/MediaAdminGate.jsx';
import MediaAdmin from '../../../shared/ui/admin/MediaAdmin.jsx';
import CookieConsent from '../../../shared/ui/CookieConsent.jsx';
import { BrowserRouter, Routes, Route, Link, useParams, Navigate, useLocation, useNavigate } from 'react-router-dom';
import Profile from './features/profile/Profile.jsx';
import { useActivity } from './hooks/useActivity.js';
import { useReactions } from './hooks/useReactions.js';
import Compose from './features/content/Compose.jsx';
import Feed from './features/content/Feed.jsx';
import { advertising } from './api/advertising.js';
import Icon from './components/Icon.jsx';
import AuthPage from './features/auth/AuthPage.jsx';
import AccountMenu from './features/auth/AccountMenu.jsx';
import { useAuth } from './hooks/useAuth.js';
import { request } from './api/request.js';
import PublisherAuthorization from '../../../shared/ui/PublisherAuthorization.jsx';
import './styles.css';
import './media.css';
import './activity.css';
import '../../../shared/ui/field-focus.css';
function Category() {
  const { category } = useParams();
  return <Navigate replace to={'/?category=' + encodeURIComponent(category)} />;
}
function Header({ auth, profile }) {
  const location = useLocation();
  const navigate = useNavigate();
  return <header className="social-header"><div className="header-inner">
    <Link className="brand" to="/" aria-label="拾光首页"><span className="brand-mark" aria-hidden="true"><Icon name="sun" size={21} /></span>拾光</Link>
    <form key={location.search} className="header-search" role="search" onSubmit={e => { e.preventDefault(); const q = new FormData(e.currentTarget).get('q').trim(); navigate(q ? '/?q=' + encodeURIComponent(q) : '/'); }}><Icon name="search" size={17} /><input name="q" aria-label="搜索图文" placeholder="搜索动态、作者或话题" defaultValue={new URLSearchParams(location.search).get('q') || ''} /><button>搜索</button></form>
    <div className="header-account">
      <Link className="publish-link" to="/compose"><Icon name="edit" size={16} />发动态</Link>
      {auth.user ? <AccountMenu auth={auth} profile={profile} />
        : !auth.loading && <Link className="profile-link" to="/login">登录 / 注册</Link>}
    </div>
  </div></header>;
}
function RequireMember({ auth, children }) {
  const { pathname, search } = useLocation();
  if (auth.loading) return <p className="empty">正在确认登录状态…</p>;
  return auth.user ? children : <Navigate replace to="/login"
    state={{ from: pathname + search }} />;
}

function Site({ auth }) {
  const activity = useActivity(auth.user);
  const { reactions, toggle, reactionError } = useReactions(auth.user?.id);
  const navigate = useNavigate();
  function reactToPost(id, kind) {
    if (auth.user) toggle(id, kind);
    else navigate('/login', { state: { from: '/posts/' + id } });
  }
  return <><Header auth={auth} profile={activity.profile} /><main>{reactionError && <p className="error" role="alert">{reactionError}</p>}<Routes>
    <Route path="/" element={<Feed activity={activity} reactions={reactions} toggle={reactToPost} />} /><Route path="/category/:category" element={<Category />} />
    <Route path="/posts/:id" element={<Feed detail activity={activity} reactions={reactions} toggle={reactToPost} />} />
    <Route path="/compose" element={<RequireMember auth={auth}><Compose activity={activity} /></RequireMember>} />
    <Route path="/profile" element={<RequireMember auth={auth}><Profile activity={activity} reactions={reactions} /></RequireMember>} />
    <Route path="/login" element={<AuthPage key="login" auth={auth} />} />
    <Route path="/register" element={<AuthPage key="register" auth={auth} register />} />
    <Route path="*" element={<section className="empty">页面不存在，<Link to="/">返回首页</Link></section>} />
  </Routes></main><CookieConsent advertising={advertising} accountKey={auth.user?.id ?? 'guest'} /></>;
}

export default function App() {
  const auth = useAuth();
  return <BrowserRouter><MediaAdminGate request={request} user={auth.user} loading={auth.loading}><Routes>
    <Route path="/admin" element={<MediaAdmin request={request} user={auth.user} theme="social" />} />
    <Route path="/ad-positions" element={<MediaAdmin request={request} user={auth.user} theme="social" />} />
    <Route path="/ad-platform" element={<Navigate replace to="/ad-positions" />} />
    <Route path="/publisher-authorization" element={<PublisherAuthorization key={auth.user?.id || 'guest'} request={request} />} />
    <Route path="/*" element={<Site key={auth.user?.id || 'guest'} auth={auth} />} />
  </Routes></MediaAdminGate></BrowserRouter>;
}
