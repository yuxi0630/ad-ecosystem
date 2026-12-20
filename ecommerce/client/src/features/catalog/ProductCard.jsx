import { Link } from 'react-router-dom';
export default function ProductCard({ product }) {
  return (
    <Link className="goods-card" to={'/products/' + product.id}>
      <div className="goods-image"><img src={product.imageUrl} alt="" loading="lazy" /></div>
      <div className="goods-info">
        <p>{product.category}</p>
        <h3>{product.name}</h3>
        <div className="goods-amount">
          <span className="goods-price"><small>¥</small>{Number(product.price).toFixed(2)}</span>
          {Number(product.listPrice) > Number(product.price) && <del>¥{Number(product.listPrice).toFixed(2)}</del>}
        </div>
        {product.shopName && <small className="goods-merchant">{product.shopName}</small>}
        {product.salesCount != null && <small className="goods-merchant">
          {product.stock === 0 && '暂时缺货 · '}已售 {product.salesCount}
        </small>}
      </div>
    </Link>
  );
}
