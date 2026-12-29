import NewsArticleContent from '../../../../../shared/ui/NewsArticleContent.jsx';
import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import AdCard from '../advertising/AdCard.jsx';
import Comments from './Comments.jsx';
import NewsLikeButton from './NewsLikeButton.jsx';
import HotList from './HotList.jsx';

const categoryUrl = category => '/?category=' + encodeURIComponent(category);
const byPopularity = (a, b) => b.viewCount - a.viewCount;

export default function ArticleView({ id, articles, user }) {
  const { data, error } = useResource('articles/' + id);
  useEffect(() => { window.scrollTo(0, 0); }, [id]);
  const article = data?.id === Number(id) ? data : null;
  if (!article) return error
    ? <p className="empty" role="alert">{error} <Link to="/">返回首页</Link></p>
    : <p className="empty" role="status">正在加载正文…</p>;

  const others = articles.filter(item => item.id !== article.id);
  const related = others.filter(item => item.category === article.category);
  const popular = others.filter(item => item.category !== article.category).sort(byPopularity);
  const recommendations = [...related, ...popular].slice(0, 6);

  return <div className="article-layout">
    <article className="reading">
      <nav className="breadcrumb" aria-label="当前位置">
        <Link to="/">首页</Link><span aria-hidden="true">›</span><Link to={categoryUrl(article.category)}>{article.category}</Link>
      </nav>
      <NewsArticleContent article={article} footer={<Link to={categoryUrl(article.category)}>返回{article.category}频道 <span aria-hidden="true">→</span></Link>} />
      <NewsLikeButton key={article.id} articleId={article.id} user={user} />
      <AdCard slot="article-comments" category={article.category} />
      <Comments articleId={id} user={user} />
    </article>
    <aside className="article-aside" aria-label="推荐资讯">
      <HotList articles={recommendations} related />
      <AdCard category={article.category} />
    </aside>
  </div>;
}
