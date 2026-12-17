import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import { useShopSession } from '../../hooks/useShopSession.js';
import { mockMode } from '../../api/request.js';

export default function ShopHeader() {
  const { user, logout } = useShopSession();
  const { data: categories } = useResource('categories');
  const location = useLocation();
  const navigate = useNavigate();
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  const home = location.pathname === '/' && !location.search;
  const catalog = location.pathname.startsWith('/products');

  function search(event) {
    event.preventDefault();
    const query = new FormData(event.currentTarget).get('q').trim();
    navigate('/products' + (query ? '?q=' + encodeURIComponent(query) : ''));
  }

  return <>
    <div className="shop-utility">
      <div className="shop-container">
        {mockMode && <span className="environment-label">Mock 演示</span>}
        <nav aria-label="账号导航">
          {user ? <>
            <Link to="/account">{user.nickname}</Link>
            {user.role === 'MERCHANT' && <Link to="/merchant">商家工作室</Link>}
            <button type="button" onClick={logout}>退出登录</button>
          </> : <>
            <Link to="/login">登录</Link>
            <Link to="/register">注册</Link>
          </>}
        </nav>
      </div>
    </div>
    <header className="shop-header">
      <div className="shop-container shop-header-row">
        <Link className="shop-brand" to="/">
          <span className="brand-mark"><svg width="21" height="21" viewBox="0 0 32 32" aria-hidden="true"><path d="M6 9h20l-2 19H8L6 9Zm5 2V8a5 5 0 0 1 10 0v3" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg></span>
          栖物优选
        </Link>
        <nav className="shop-primary-nav" aria-label="商城导航">
          <Link aria-current={home ? 'page' : undefined} to="/">首页</Link>
          <Link aria-current={catalog && !category ? 'page' : undefined} to="/products">全部商品</Link>
        </nav>
        <form key={location.search} className="header-search" role="search" onSubmit={search}>
          <input name="q" aria-label="搜索商品" placeholder="搜索商品" defaultValue={params.get('q') || ''} />
          <button>搜索</button>
        </form>
      </div>
    </header>
    {catalog && categories?.length > 0 && <nav className="shop-navigation" aria-label="商品栏目">
      <div className="shop-container">
        {categories.map(item => <Link key={item} aria-current={category === item ? 'page' : undefined}
          to={'/products?category=' + encodeURIComponent(item)}>{item}</Link>)}
      </div>
    </nav>}
  </>;
}
