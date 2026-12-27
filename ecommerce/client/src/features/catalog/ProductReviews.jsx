import { useResource } from '../../hooks/useResource.js';

export default function ProductReviews({ id }) {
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
