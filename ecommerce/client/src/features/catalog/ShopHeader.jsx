import { useId, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import { useShopSession } from '../../hooks/useShopSession.js';
import { orderCategories } from './categoryOrder.js';

const categoryPreviewCount = 10;

function CategoryNavigation({ categories, category }) {
  const [expanded, setExpanded] = useState(false);
  const categoryListId = useId();
  const preview = categories.slice(0, categoryPreviewCount);

  if (category && categories.includes(category) && !preview.includes(category)) {
    preview[categoryPreviewCount - 1] = category;
  }

  const remaining = categories.filter(item => !preview.includes(item));
  const categoryLink = item => <Link key={item} aria-current={category === item ? 'page' : undefined}
    to={'/products?category=' + encodeURIComponent(item)}>{item}</Link>;

  return <nav className="shop-navigation" aria-label="商品栏目">
    <div className="shop-container shop-category-grid">
      <div id={categoryListId} className="shop-navigation-row">
        {preview.map(categoryLink)}
        {expanded && remaining.map(categoryLink)}
      </div>
      {remaining.length > 0 && <button type="button" className="shop-navigation-toggle"
          aria-expanded={expanded} aria-controls={categoryListId} onClick={() => setExpanded(open => !open)}>
          {expanded ? '收起分类' : '展开分类'}
          <span className="shop-navigation-chevron" aria-hidden="true" />
        </button>}

    </div>
  </nav>;
}

function CatalogCategoryNavigation({ category }) {
  const { data: categories } = useResource('categories');
  if (!categories?.length) return null;
  return <CategoryNavigation categories={orderCategories(categories)} category={category} />;
}

export default function ShopHeader() {
  const { user, logout } = useShopSession();
  const location = useLocation();
  const navigate = useNavigate();
  const params = new URLSearchParams(location.search);
  const category = params.get('category') || '';
  const home = location.pathname === '/' && !location.search;
  const catalog = location.pathname.startsWith('/products');
  const profilePage = location.pathname.replace(/\/$/, '') === '/account';
  const accountPage = ['/login', '/register'].includes(location.pathname.replace(/\/$/, ''));

  function search(event) {
    event.preventDefault();
    const query = new FormData(event.currentTarget).get('q').trim();
    navigate('/products' + (query ? '?q=' + encodeURIComponent(query) : ''));
  }

  return <>
    <header className="shop-header">
      <div className="shop-utility">
        <div className="shop-container">
          <Link className="shop-brand" to="/">
            <span className="brand-mark"><svg width="21" height="21" viewBox="0 0 32 32" aria-hidden="true"><path d="M6 9h20l-2 19H8L6 9Zm5 2V8a5 5 0 0 1 10 0v3" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" /></svg></span>
            栖物优选
          </Link>
          {!accountPage && <nav aria-label="账号导航">
            {user ? <>
              <Link className="shop-center-link" to="/account"><span className="shop-nav-avatar" aria-hidden="true">{Array.from(user.nickname || user.username)[0]?.toUpperCase()}</span>个人中心</Link>
              {user.role === 'MERCHANT' && <Link to="/merchant">商城运营后台</Link>}
              <button type="button" onClick={logout}>退出登录</button>
            </> : <>
              <Link to="/login">登录</Link>
              <Link to="/register">注册</Link>
            </>}
          </nav>}
        </div>
      </div>
      {!accountPage && !profilePage && <div className="shop-container shop-header-row">
        <nav className="shop-primary-nav" aria-label="商城导航">
          <Link aria-current={home ? 'page' : undefined} to="/">首页</Link>
          <Link aria-current={catalog && !category ? 'page' : undefined} to="/products">全部商品</Link>
        </nav>
        <form key={location.search} className="header-search" role="search" onSubmit={search}>
          <input name="q" aria-label="搜索商品" placeholder="搜索商品" defaultValue={params.get('q') || ''} />
          <button>搜索</button>
        </form>
      </div>}
    </header>
    {catalog && <CatalogCategoryNavigation category={category} />}
  </>;
}
