import { useState } from 'react';
import { Link } from 'react-router-dom';
import ProductCard from './ProductCard.jsx';
import FeaturedCarousel from './FeaturedCarousel.jsx';

const categoryUrl = category => '/products?category=' + encodeURIComponent(category);

export default function StorefrontHome({ products, categories }) {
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

  return <>
    <section className={allCategories ? 'mall-hero categories-expanded' : 'mall-hero'} aria-label="推荐和分类">
      <FeaturedCarousel products={highlights} />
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
