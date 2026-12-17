import { BrowserRouter, Routes, Route, Link, useParams, Navigate, useLocation, useNavigate } from 'react-router-dom';
import Feed from './features/content/Feed.jsx';
import Consent from './components/Consent.jsx';
import { useResource } from './hooks/useResource.js';
import './styles.css';
import './media.css';
function Category() { const { category } = useParams(); return <Navigate replace to={'/?category=' + encodeURIComponent(category)} />; }
function NewsHeader() {
  const location = useLocation();
  const navigate = useNavigate();
  const { data: categories } = useResource('content-categories');
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  return <><header className="news-masthead"><div className="masthead-inner"><Link className="brand" to="/">澄明<span>资讯</span></Link><small className="environment-label">Mock 演示 · 虚构资讯</small><form key={location.search} className="news-search" onSubmit={e => { e.preventDefault(); const q = new FormData(e.currentTarget).get('q').trim(); navigate(q ? '/?q=' + encodeURIComponent(q) : '/'); }}><input name="q" aria-label="搜索新闻" placeholder="搜索新闻资讯" defaultValue={params.get('q') || ''} /><button>搜索</button></form></div></header>
  <nav className="news-navigation" aria-label="新闻栏目"><div><Link className={!category && location.pathname === '/' ? 'selected' : ''} to="/">首页</Link>{categories?.map(c => <Link className={category === c ? 'selected' : ''} key={c} to={'/?category=' + encodeURIComponent(c)}>{c}</Link>)}<Link to="/#focus">要闻</Link><Link to="/#latest">最新资讯</Link></div></nav></>;
}
export default function App() {
  return <BrowserRouter><NewsHeader /><main><Routes><Route path="/" element={<Feed />} /><Route path="/category/:category" element={<Category />} /><Route path="/posts/:id" element={<Feed detail />} /><Route path="*" element={<p className="empty">页面不存在 <Link to="/">返回首页</Link></p>} /></Routes></main><footer><span>澄明资讯</span><p>本站内容为虚构样例，仅供项目展示。</p></footer><Consent /></BrowserRouter>;
}
