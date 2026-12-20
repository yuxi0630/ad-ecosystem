import { BrowserRouter, Routes, Route, Link, useParams, Navigate, useLocation, useNavigate } from 'react-router-dom';
import Feed from './features/content/Feed.jsx';
import Consent from './components/Consent.jsx';
import { useResource } from './hooks/useResource.js';
import './styles.css';

function Category() {
  const { category } = useParams();
  return <Navigate replace to={'/?category=' + encodeURIComponent(category)} />;
}

function NewsHeader() {
  const location = useLocation();
  const navigate = useNavigate();
  const { data: categories } = useResource('content-categories');
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  const onHomepage = location.pathname === '/' && !category && !params.has('q');

  function search(event) {
    event.preventDefault();
    const query = new FormData(event.currentTarget).get('q').trim();
    navigate(query ? '/?q=' + encodeURIComponent(query) : '/');
  }

  return <header className="news-masthead">
    <div className="masthead-inner">
      <Link className="brand" to="/">澄明<span>资讯</span></Link>
      <form key={location.search} className="news-search" role="search" onSubmit={search}>
        <input name="q" aria-label="搜索新闻" placeholder="搜索新闻" defaultValue={params.get('q') || ''} />
        <button>搜索</button>
      </form>
    </div>
    <nav className="news-navigation" aria-label="新闻栏目"><div>
      <Link aria-current={onHomepage ? 'page' : undefined} to="/">推荐</Link>
      {categories?.map(name => <Link aria-current={category === name ? 'page' : undefined}
        key={name} to={'/?category=' + encodeURIComponent(name)}>{name}</Link>)}
    </div></nav>
  </header>;
}

export default function App() {
  return <BrowserRouter>
    <NewsHeader />
    <main><Routes>
      <Route path="/" element={<Feed />} />
      <Route path="/category/:category" element={<Category />} />
      <Route path="/posts/:id" element={<Feed detail />} />
      <Route path="*" element={<p className="empty">页面不存在 <Link to="/">返回首页</Link></p>} />
    </Routes></main>
    <Consent />
  </BrowserRouter>;
}
