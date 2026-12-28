import { Link } from 'react-router-dom';
import { useProductView } from '../../hooks/useProductView.js';
import ProductCard from './ProductCard.jsx';
import ProductReviews from './ProductReviews.jsx';
import FavoriteButton from './FavoriteButton.jsx';

const categoryUrl = category => '/products?category=' + encodeURIComponent(category);
const price = product => Number(product.price).toFixed(2);

export default function ProductDetail({ product, related }) {
  const collection = categoryUrl(product.category);
  const shopName = product.shopName || product.merchant;
  const hasSpecifications = product.specifications?.length > 0;
  useProductView(product.id);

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
          <FavoriteButton key={product.id} productId={product.id} />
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
