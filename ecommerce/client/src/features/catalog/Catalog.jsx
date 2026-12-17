import { useState } from 'react';
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import ProductCard from './ProductCard.jsx';

const pageSize = 8;
const categoryUrl = category => '/products?category=' + encodeURIComponent(category);
const productUrl = product => '/products/' + product.id;
const price = product => Number(product.price).toFixed(2);

function StorefrontHome({ products, categories }) {
  const [slide, setSlide] = useState(0);
  const productByName = new Map();
  for (const product of products) {
    if (!productByName.has(product.name)) productByName.set(product.name, product);
  }
  const uniqueProducts = Array.from(productByName.values());
  const highlights = uniqueProducts.slice(0, 3);
  const current = highlights.length ? slide % highlights.length : 0;
  const featured = highlights[current];

  return <>
    <section className="mall-hero" aria-label="推荐和分类">
      <div className="hero-banner">
        {featured ? <>
          <div className="banner-copy">
            <Link className="recommendation-label" to={categoryUrl(featured.category)}>{featured.category}精选</Link>
            <h1>{featured.name.split(' · ').pop()}</h1>
            <p className="banner-description">{featured.description}</p>
            <span className="banner-price">¥ {price(featured)}</span>
            <Link className="browse-button" to={productUrl(featured)}>查看商品 <span aria-hidden="true">→</span></Link>
          </div>
          <Link className="banner-product" to={productUrl(featured)} aria-label={'查看' + featured.name}>
            <img src={featured.imageUrl} alt={featured.name} fetchPriority="high" />
          </Link>
          {highlights.length > 1 && <div className="banner-controls" aria-label="推荐商品切换">
            <button type="button" aria-label="上一件推荐商品" onClick={() => setSlide((current + highlights.length - 1) % highlights.length)}>‹</button>
            <span aria-live="polite">{current + 1} / {highlights.length}</span>
            <button type="button" aria-label="下一件推荐商品" onClick={() => setSlide((current + 1) % highlights.length)}>›</button>
          </div>}
        </> : <h1 className="empty">暂无推荐商品</h1>}
      </div>
      {categories?.length > 0 && <nav className="category-menu" aria-label="商品分类">
        <h2>按分类选购</h2>
        {categories.map(category => {
          const example = products.find(product => product.category === category);
          return <Link key={category} to={categoryUrl(category)}>
            {example && <img src={example.imageUrl} alt="" loading="lazy" />}
            <span className="category-name">{category}</span><span className="category-arrow" aria-hidden="true">›</span>
          </Link>;
        })}
      </nav>}
    </section>
    <section className="goods-section" aria-labelledby="featured-title">
      <div className="goods-heading"><h2 id="featured-title">日常好物</h2><Link to="/products">查看全部 <span aria-hidden="true">→</span></Link></div>
      {uniqueProducts.length > 0 ? <div className="goods-grid featured-goods">
        {uniqueProducts.slice(0, 5).map(product => <ProductCard key={product.id} product={product} />)}
      </div> : <p className="empty">暂无在售商品</p>}
    </section>
  </>;
}

function ProductDetail({ product, related }) {
  const collection = categoryUrl(product.category);

  return <>
    <nav className="shop-breadcrumb" aria-label="当前位置">
      <Link to="/products">全部商品</Link><span aria-hidden="true">/</span>
      <Link to={collection}>{product.category}</Link><span aria-hidden="true">/</span>
      <span aria-current="page">商品详情</span>
    </nav>
    <section className="product-detail" aria-labelledby="product-title">
      <div className="detail-image"><img src={product.imageUrl} alt={product.name} /></div>
      <div className="detail-info">
        <h1 id="product-title">{product.name}</h1>
        <div className="detail-price"><span className="goods-price"><small>¥</small>{price(product)}</span></div>
        <p className="detail-description">{product.description}</p>
        <dl className="product-specs">
          <dt>商品分类</dt><dd><Link to={collection}>{product.category}</Link></dd>
          <dt>商品标签</dt><dd>{product.tags.join(' / ')}</dd>
          <dt>所属商家</dt><dd>{product.merchant}</dd>
        </dl>
        <p className="showcase-note">商品为展示与推广演示。</p>
        <Link className="browse-button" to="/products">继续浏览 <span aria-hidden="true">→</span></Link>
      </div>
    </section>
    {related.length > 0 && <section className="goods-section" aria-labelledby="related-title">
      <div className="goods-heading"><h2 id="related-title">同类好物</h2><Link to={collection}>查看该分类 <span aria-hidden="true">→</span></Link></div>
      <div className="goods-grid">{related.map(item => <ProductCard product={item} key={item.id} />)}</div>
    </section>}
  </>;
}

export default function Catalog({ detail = false }) {
  const { data: products, error } = useResource('products');
  const { data: categories } = useResource('categories');
  const { id } = useParams();
  const location = useLocation();
  const [params, setParams] = useSearchParams();
  const category = params.get('category') || '';
  const query = params.get('q') || '';
  const sort = params.get('sort') || 'default';
  const home = location.pathname === '/' && !params.toString();
  const available = (products || []).filter(product => product.status === 'ON_SHELF');

  function filter(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value); else next.delete(key);
    if (key !== 'page') next.delete('page');
    setParams(next);
  }

  if (error) return <p role="alert">{error}</p>;
  if (!products) return <p className="empty">正在加载商品…</p>;
  if (home) return <StorefrontHome products={available} categories={categories} />;
  if (detail) {
    const product = available.find(item => item.id === Number(id));
    if (!product) return <p className="empty">商品不存在或已下架。<Link to="/products">返回商品列表</Link></p>;
    const related = available.filter(item => item.id !== product.id && item.category === product.category).slice(0, 4);
    return <ProductDetail product={product} related={related} />;
  }

  const items = available.filter(product => (!category || product.category === category)
    && [product.name, product.category, product.tags.join(' '), product.description].join(' ').toLowerCase().includes(query.toLowerCase()))
    .sort((a, b) => sort === 'price-asc' ? Number(a.price) - Number(b.price)
      : sort === 'price-desc' ? Number(b.price) - Number(a.price) : a.id - b.id);
  const pages = Math.max(1, Math.ceil(items.length / pageSize));
  const page = Math.max(1, Math.min(pages, Number(params.get('page')) || 1));

  return <section className="catalog-panel" aria-labelledby="catalog-title">
    <div className="catalog-toolbar">
      <div>
        <h1 id="catalog-title">{query ? '“' + query + '”的搜索结果' : category || '全部商品'}</h1>
        <p>共 {items.length} 件商品</p>
      </div>
      <label className="catalog-sort">排序<select value={sort} onChange={event => filter('sort', event.target.value)}>
        <option value="default">默认顺序</option><option value="price-asc">价格从低到高</option><option value="price-desc">价格从高到低</option>
      </select></label>
    </div>
    <div className="goods-grid">
      {items.slice((page - 1) * pageSize, page * pageSize).map(product => <ProductCard product={product} key={product.id} />)}
    </div>
    {!items.length && <p className="empty">没有找到相关商品，试试其他关键词或分类。</p>}
    {pages > 1 && <div className="pagination" aria-label="商品分页">
      <button disabled={page <= 1} onClick={() => filter('page', String(page - 1))}>上一页</button>
      <span>{page} / {pages}</span>
      <button disabled={page >= pages} onClick={() => filter('page', String(page + 1))}>下一页</button>
    </div>}
  </section>;
}
