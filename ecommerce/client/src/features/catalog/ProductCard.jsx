import { Link } from 'react-router-dom';
export default function ProductCard({ product }) {
  return (
    <Link className="goods-card" to={'/products/' + product.id}>
      <div className="goods-image"><img src={product.imageUrl} alt="" loading="lazy" /></div>
      <div className="goods-info">
        <p>{product.category}</p>
        <h3>{product.name}</h3>
        <span className="goods-price"><small>¥</small>{Number(product.price).toFixed(2)}</span>
      </div>
    </Link>
  );
}
