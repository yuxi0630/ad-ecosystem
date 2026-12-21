import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

const categoryUrl = category => '/products?category=' + encodeURIComponent(category);
const productUrl = product => '/products/' + product.id;
const price = product => Number(product.price).toFixed(2);

export default function FeaturedCarousel({ products }) {
  const [slide, setSlide] = useState(0);
  const count = products.length;
  const current = count ? slide % count : 0;

  useEffect(() => {
    if (count <= 1) return;
    const timer = window.setInterval(() => {
      if (!document.hidden) setSlide(index => (index + 1) % count);
    }, 5000);
    return () => window.clearInterval(timer);
  }, [count, current]);

  return <div className="hero-banner" role="region" aria-roledescription="轮播图" aria-label="精选商品">
    {count === 0 && <h1 className="empty">暂无推荐商品</h1>}
    {products.map((product, index) => <div className="banner-slide" key={product.id}
      data-active={index === current} inert={index !== current} aria-hidden={index !== current || undefined}>
      <div className="banner-copy">
        <Link className="recommendation-label" to={categoryUrl(product.category)}>{product.category}精选</Link>
        <h1>{product.name.split(' · ').pop()}</h1>
        <p className="banner-description">{product.description}</p>
        <span className="banner-price">¥ {price(product)}</span>
        <Link className="browse-button" to={productUrl(product)}>查看商品 <span aria-hidden="true">→</span></Link>
      </div>
      <Link className="banner-product" to={productUrl(product)} aria-label={'查看' + product.name}>
        <img src={product.imageUrl} alt={product.name} fetchPriority={index === 0 ? 'high' : 'low'} />
      </Link>
    </div>)}
    {count > 1 && <div className="banner-controls" aria-label="推荐商品切换">
      <button type="button" aria-label="上一件推荐商品" onClick={() => setSlide(index => (index + count - 1) % count)}>‹</button>
      <span>{current + 1} / {count}</span>
      <button type="button" aria-label="下一件推荐商品" onClick={() => setSlide(index => (index + 1) % count)}>›</button>
    </div>}
  </div>;
}
