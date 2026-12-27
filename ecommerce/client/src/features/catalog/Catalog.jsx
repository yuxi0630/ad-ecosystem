import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import ProductCard from './ProductCard.jsx';
import StorefrontHome from './StorefrontHome.jsx';
import ProductDetail from './ProductDetail.jsx';
import { orderCategories } from './categoryOrder.js';

const pageSize = 8;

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
