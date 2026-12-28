import { Link } from 'react-router-dom';

export default function HotList({ articles, related }) {
  if (!articles.length) return null;
  return <section className="hot-list" aria-labelledby="hot-title">
    <h2 id="hot-title">{related ? '相关阅读' : '阅读热榜'}</h2>
    <ol>{articles.map((article, index) => <li key={article.id}>
      <span className="hot-index" aria-hidden="true">{index + 1}</span>
      <Link to={'/posts/' + article.id}>{article.title}</Link>
    </li>)}</ol>
  </section>;
}
