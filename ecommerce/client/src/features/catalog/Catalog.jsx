import { useEffect, useRef, useState } from 'react';
import { advertising } from '../../api/advertising.js';
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import ProductCard from './ProductCard.jsx';
import { orderCategories } from './categoryOrder.js';

const pageSize = 8;
const categoryUrl = category => '/products?category=' + encodeURIComponent(category);
const productUrl = product => '/products/' + product.id;
const price = product => Number(product.price).toFixed(2);

function StorefrontHome({ products, categories }) {
  const [slide, setSlide] = useState(0);
  const [allCategories, setAllCategories] = useState(false);
  const productByName = new Map();
  for (const product of products) {
    if (!productByName.has(product.name)) productByName.set(product.name, product);
  }
  const uniqueProducts = Array.from(productByName.values());
  const featuredByCategory = new Map();
  for (const product of uniqueProducts) {
    if (!featuredByCategory.has(product.category)) featuredByCategory.set(product.category, product);
  }
  const featuredGoods = [...new Set([...featuredByCategory.values(), ...uniqueProducts])].slice(0, 10);
  const highlights = featuredGoods.slice(0, 3);
  const visibleCategories = allCategories ? categories : categories?.slice(0, 4);
  const current = highlights.length ? slide % highlights.length : 0;
  const featured = highlights[current];

  return <>
    <section className={allCategories ? 'mall-hero categories-expanded' : 'mall-hero'} aria-label="推荐和分类">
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
        {visibleCategories.map(category => {
          const example = featuredByCategory.get(category);
          return <Link key={category} to={categoryUrl(category)}>
            {example && <img src={example.imageUrl} alt="" loading="lazy" />}
            <span className="category-name">{category}</span><span className="category-arrow" aria-hidden="true">›</span>
          </Link>;
        })}
        {categories.length > 4 && <button type="button" className="shop-navigation-toggle category-menu-toggle"
          aria-expanded={allCategories} onClick={() => setAllCategories(open => !open)}>
          {allCategories ? '收起分类' : `全部 ${categories.length} 个分类`} <span className="shop-navigation-chevron" aria-hidden="true" />
        </button>}
      </nav>}
    </section>
    <section className="goods-section" aria-labelledby="featured-title">
      <div className="goods-heading"><h2 id="featured-title">日常好物</h2><Link to="/products">查看全部 <span aria-hidden="true">→</span></Link></div>
      {uniqueProducts.length > 0 ? <div className="goods-grid featured-goods">
        {featuredGoods.map(product => <ProductCard key={product.id} product={product} />)}
      </div> : <p className="empty">暂无在售商品</p>}
    </section>
  </>;
}

function ProductDetail({ product, related }) {
  const collection = categoryUrl(product.category);
  const shopName = product.shopName || product.merchant;
  const hasSpecifications = product.specifications?.length > 0;
  const lastProduct = useRef(null);
  useEffect(() => {
    if (lastProduct.current !== product.id) {
      lastProduct.current = product.id;
      advertising.trackProductView(product.id, crypto.randomUUID());
    }
  }, [product.id]);

  return <>
    <nav className="shop-breadcrumb" aria-label="当前位置">
      <Link to="/products">全部商品</Link><span aria-hidden="true">/</span>
      <Link to={collection}>{product.category}</Link><span aria-hidden="true">/</span>
      <span aria-current="page">商品详情</span>
    </nav>
    <section className="product-detail" aria-labelledby="product-title">
      <div className="detail-image"><img src={product.imageUrl} alt={product.name} fetchPriority="high" /></div>
      <div className="detail-info">
        {shopName && <p className="detail-shop">{shopName}</p>}
        <h1 id="product-title">{product.name}</h1>
        {product.brand && <p className="detail-brand">品牌 · {product.brand}</p>}
        <div className="detail-price">
          <div className="price-line">
            <span className="goods-price"><small>¥</small>{price(product)}</span>
            {Number(product.listPrice) > Number(product.price) && <del>¥{Number(product.listPrice).toFixed(2)}</del>}
          </div>
          {(product.stock != null || product.salesCount != null) && <div className="detail-stock">
            {product.stock != null && <span>{product.stock ? `库存 ${product.stock.toLocaleString('zh-CN')} 件` : '暂时缺货'}</span>}
            {product.salesCount != null && <span>已售 {product.salesCount.toLocaleString('zh-CN')} 件</span>}
          </div>}
        </div>
        {product.description && <p className="detail-description">{product.description}</p>}
        {product.tags.length > 0 && <ul className="detail-tags" aria-label="商品标签">
          {product.tags.map(tag => <li key={tag}><Link to={'/products?q=' + encodeURIComponent(tag)}>{tag}</Link></li>)}
        </ul>}
        <div className="detail-actions">
          <Link className="browse-button" to={collection}>浏览同类商品 <span aria-hidden="true">→</span></Link>
          <a href="#product-reviews">查看评价</a>
        </div>
      </div>
    </section>
    <div className={hasSpecifications ? 'product-information has-specs' : 'product-information'}>
      {hasSpecifications && <section className="detail-panel" aria-labelledby="spec-title">
        <h2 id="spec-title">商品规格</h2>
        <dl className="spec-list">{product.specifications.map(spec => {
          const separator = spec.indexOf('：');
          return <div key={spec}>
            <dt>{separator > 0 ? spec.slice(0, separator) : '规格'}</dt>
            <dd>{separator > 0 ? spec.slice(separator + 1).trim() : spec}</dd>
          </div>;
        })}</dl>
      </section>}
      <ProductReviews key={product.id} id={product.id} />
    </div>
    {related.length > 0 && <section className="goods-section" aria-labelledby="related-title">
      <div className="goods-heading"><h2 id="related-title">同类好物</h2><Link to={collection}>查看该分类 <span aria-hidden="true">→</span></Link></div>
      <div className="goods-grid">{related.map(item => <ProductCard product={item} key={item.id} />)}</div>
    </section>}
  </>;
}

function ProductReviews({ id }) {
  const { data, error } = useResource('products/' + id + '/reviews');
  const average = data?.length
    ? (data.reduce((total, review) => total + review.rating, 0) / data.length).toFixed(1)
    : null;
  return <section className="detail-panel reviews-panel" id="product-reviews" aria-labelledby="reviews-title">
    <div className="review-heading"><h2 id="reviews-title">商品评价</h2>
      {average && <span><strong>{average}</strong> / 5 · {data.length} 条</span>}
    </div>
    {error && <p className="review-status" role="alert">{error}</p>}
    {!error && !data && <p className="review-status" role="status">正在加载评价…</p>}
    {data?.length === 0 && <p className="review-status">暂无商品评价</p>}
    {data?.length > 0 && <ul className="product-reviews">{data.map(review => <li key={review.id}>
      <div className="review-meta">
        <span className="review-avatar" aria-hidden="true">{review.nickname.slice(0, 1)}</span>
        <div className="review-author"><strong>{review.nickname}</strong>
          <span role="img" className="review-stars" aria-label={`评分 ${review.rating} 分，满分 5 分`}>
            {'★'.repeat(review.rating)}<span>{'★'.repeat(5 - review.rating)}</span>
          </span>
        </div>
        <time dateTime={review.publishedAt}>{review.publishedAt}</time>
      </div>
      <p>{review.body}</p>
    </li>)}</ul>}
  </section>;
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
  if (home) return <StorefrontHome products={available} categories={orderCategories(categories)} />;
  if (detail) {
    const product = available.find(item => item.id === Number(id));
    if (!product) return <p className="empty">商品不存在或已下架。<Link to="/products">返回商品列表</Link></p>;
    const related = available.filter(item => item.id !== product.id && item.category === product.category).slice(0, 4);
    return <ProductDetail product={product} related={related} />;
  }

  const items = available.filter(product => (!category || product.category === category)
    && [product.name, product.brand, product.shopName, product.category, product.tags.join(' '), product.description]
      .join(' ').toLowerCase().includes(query.toLowerCase()))
    .sort((a, b) => sort === 'price-asc' ? Number(a.price) - Number(b.price)
      : sort === 'price-desc' ? Number(b.price) - Number(a.price)
        : Number(Boolean(b.sourceUrl)) - Number(Boolean(a.sourceUrl)) || a.id - b.id);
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
