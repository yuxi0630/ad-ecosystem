import { Fragment, useEffect } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import AdCard from '../advertising/AdCard.jsx';
import Comments from './Comments.jsx';
import NewsLikeButton from './NewsLikeButton.jsx';

const pageSize = 10;
const articleUrl = article => '/posts/' + article.id;
const categoryUrl = category => '/?category=' + encodeURIComponent(category);
const byPopularity = (a, b) => b.viewCount - a.viewCount;
const byDate = (a, b) => b.publishedAt.localeCompare(a.publishedAt);

function HotList({ articles, related }) {
  if (!articles.length) return null;
  return <section className="hot-list" aria-labelledby="hot-title">
    <h2 id="hot-title">{related ? '相关阅读' : '阅读热榜'}</h2>
    <ol>{articles.map((article, index) => <li key={article.id}>
      <span className="hot-index" aria-hidden="true">{index + 1}</span>
      <Link to={articleUrl(article)}>{article.title}</Link>
    </li>)}</ol>
  </section>;
}

function ArticleView({ id, articles, user }) {
  const { data, error } = useResource('articles/' + id);
  useEffect(() => { window.scrollTo(0, 0); }, [id]);
  const article = data?.id === Number(id) ? data : null;
  if (!article) return error
    ? <p className="empty" role="alert">{error} <Link to="/">返回首页</Link></p>
    : <p className="empty" role="status">正在加载正文…</p>;

  const body = article.body?.trim() || '';
  const content = body.startsWith(article.summary + ' ') ? body.slice(article.summary.length).trim() : body;
  const [lead, ...paragraphs] = content.split(/\n+/).filter(Boolean);
  const others = articles.filter(item => item.id !== article.id);
  const related = others.filter(item => item.category === article.category);
  const popular = others.filter(item => item.category !== article.category).sort(byPopularity);
  const recommendations = [...related, ...popular].slice(0, 6);

  return <div className="article-layout">
    <article className="reading">
      <nav className="breadcrumb" aria-label="当前位置">
        <Link to="/">首页</Link><span aria-hidden="true">›</span><Link to={categoryUrl(article.category)}>{article.category}</Link>
      </nav>
      <h1>{article.title}</h1>
      <div className="byline">
        <strong>{article.author}</strong>
        <time dateTime={article.publishedAt.replace(' ', 'T')}>{article.publishedAt}</time>
        {article.viewCount != null && <span>{article.viewCount.toLocaleString('zh-CN')} 次阅读</span>}
      </div>
      <div className="article-body">
        {(lead || article.summary) && <p>{lead || article.summary}</p>}
        {article.cover && <figure><img src={article.cover} alt="" /><figcaption>资料图</figcaption></figure>}
        {paragraphs.map((paragraph, index) => <p key={index}>{paragraph}</p>)}
      </div>
      <div className="article-footer">
        {article.sourceName && <span>{article.sourceName.startsWith('澄明资讯·') ? '原创故事' : '来源'} · {article.sourceName.replace(/（模拟）$/, '')}</span>}
        <Link to={categoryUrl(article.category)}>返回{article.category}频道 <span aria-hidden="true">→</span></Link>
      </div>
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

function NewsRow({ article }) {
  return <article className="news-row">
    <div className="news-row-copy">
      <h2><Link to={articleUrl(article)}>{article.title}</Link></h2>
      <p>{article.summary}</p>
      <div className="row-meta">
        <Link to={categoryUrl(article.category)}>{article.category}</Link>
        <span>{article.author}</span>
        <time dateTime={article.publishedAt.replace(' ', 'T')}>{article.publishedAt}</time>
      </div>
    </div>
    {article.cover && <Link className="news-thumbnail" to={articleUrl(article)} aria-label={article.title} tabIndex={-1}>
      <img src={article.cover} alt="" loading="lazy" />
    </Link>}
  </article>;
}

export default function Feed({ detail = false, user }) {
  const { data, error } = useResource('articles');
  const [params, setParams] = useSearchParams();
  const { id } = useParams();
  if (detail) return <ArticleView key={id} id={id} articles={data || []} user={user} />;
  if (error) return <p role="alert">{error}</p>;
  if (!data) return <p className="empty" role="status">正在加载资讯…</p>;

  const query = (params.get('q') || '').trim();
  const normalizedQuery = query.toLowerCase();
  const category = params.get('category') || '';
  const sort = params.get('sort') || 'new';
  const rows = data.filter(article => (!category || article.category === category)
    && [article.title, article.summary, article.body, article.category].join(' ').toLowerCase().includes(normalizedQuery));
  rows.sort(sort === 'popular' ? byPopularity : sort === 'old' ? (a, b) => byDate(b, a) : byDate);

  const pages = Math.max(1, Math.ceil(rows.length / pageSize));
  const page = Math.max(1, Math.min(pages, Math.floor(Number(params.get('page')) || 1)));
  const popular = [...data].sort(byPopularity).slice(0, 8);

  function filter(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== 'page') next.delete('page');
    setParams(next);
    if (key === 'page') window.scrollTo(0, 0);
  }

  return <div className="news-content-layout">
    <section className="news-results" aria-labelledby="news-results-title">
      <AdCard slot="banner" category={category} />
      <div className="list-heading">
        <h1 id="news-results-title">{query ? '搜索结果' : category || '推荐阅读'}</h1>
        <select aria-label="资讯排序" value={sort} onChange={event => filter('sort', event.target.value)}>
          <option value="new">最新发布</option><option value="popular">阅读最多</option><option value="old">最早发布</option>
        </select>
      </div>
      {query && <p className="search-result">“{query}” · {rows.length} 条资讯 <button onClick={() => filter('q', '')}>清除搜索</button></p>}
      {rows.slice((page - 1) * pageSize, page * pageSize).map((article, index) => <Fragment key={article.id}>
        <NewsRow article={article} />
        {index === 2 && <AdCard slot="feed" category={category} />}
      </Fragment>)}
      {!rows.length && <p className="empty">没有找到相关新闻。</p>}
      {pages > 1 && <nav className="pagination" aria-label="资讯分页">
        <button disabled={page <= 1} onClick={() => filter('page', String(page - 1))}>上一页</button>
        <span>{page} / {pages}</span>
        <button disabled={page >= pages} onClick={() => filter('page', String(page + 1))}>下一页</button>
      </nav>}
    </section>
    <aside className="news-aside" aria-label="热门资讯">
      <HotList articles={popular} />
      <AdCard category={category} />
    </aside>
  </div>;
}
