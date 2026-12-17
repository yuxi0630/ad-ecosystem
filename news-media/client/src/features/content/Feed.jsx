import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import AdCard from '../advertising/AdCard.jsx';
export default function Feed({ detail = false }) {
  const { data, error } = useResource('articles');
  const { data: categories } = useResource('content-categories');
  const [params, setParams] = useSearchParams();
  const [slide, setSlide] = useState(0);
  const { id } = useParams();
  const category = params.get('category') || '';
  const sort = params.get('sort') || 'new';
  function filter(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value); else next.delete(key);
    if (key !== 'page') next.delete('page');
    setParams(next);
  }
  if (error) return <p role="alert">{error}</p>;
  if (!data) return <p className="empty">正在加载资讯…</p>;
  const article = data.find(a => a.id === Number(id));
  const rows = data.filter(a => (!category || a.category === category) && (a.title + a.summary).includes(params.get('q') || '')).sort((a, b) => sort === 'old' ? a.publishedAt.localeCompare(b.publishedAt) : b.publishedAt.localeCompare(a.publishedAt));
  const pages = Math.max(1, Math.ceil(rows.length / 8));
  const page = Math.max(1, Math.min(pages, Number(params.get('page')) || 1));
  const featured = data.slice(0, 3);
  const active = featured[slide % Math.max(1, featured.length)];
  const home = !category && !params.get('q') && page === 1;
  if (detail) return article ? <>
    <div className="breadcrumb"><Link to="/">首页</Link> / <Link to={'/?category=' + encodeURIComponent(article.category)}>{article.category}</Link> / 正文</div>
    <div className="article-layout"><article className="reading"><span className="article-kicker">{article.category}观察</span><h1>{article.title}</h1><p className="byline">作者：{article.author} | {article.publishedAt} | 来源：本站虚构样例</p><div className="article-summary">{article.summary}</div><img src={article.cover} alt={article.title} />{article.body.split('\n').map((p, i) => <p key={i}>{p}</p>)}</article>
    <aside className="reading-aside"><h3 className="section-heading">延伸阅读</h3>{data.filter(a => a.id !== article.id).slice(0, 5).map(a => <Link className="related-link" key={a.id} to={'/posts/' + a.id}>{a.title}</Link>)}<AdCard /></aside></div><Link className="back-link" to="/">← 返回新闻首页</Link>
  </> : <p className="empty">新闻不存在。<Link to="/">返回首页</Link></p>;
  return <>
    {home && active && <>
      <section className="headline"><span>今日关注</span><h1><Link to={'/posts/' + active.id}>{active.title}</Link></h1><p>{active.summary}</p><div>{data.slice(3, 5).map(a => <Link key={a.id} to={'/posts/' + a.id}>{a.title}</Link>)}</div></section>
      <section className="focus-layout" id="focus"><div className="news-carousel"><Link to={'/posts/' + active.id}><img src={active.cover} alt={active.title} /><div className="carousel-caption"><small>{active.category}</small><h2>{active.title}</h2></div></Link><div className="carousel-controls"><button aria-label="上一条焦点新闻" onClick={() => setSlide((slide + featured.length - 1) % featured.length)}>‹</button><div>{featured.map((a, i) => <button aria-label={'查看第' + (i + 1) + '条焦点新闻'} aria-pressed={slide === i} key={a.id} onClick={() => setSlide(i)}>{i + 1}</button>)}</div><button aria-label="下一条焦点新闻" onClick={() => setSlide((slide + 1) % featured.length)}>›</button></div></div>
      <div className="focus-stories"><h2 className="section-heading">要闻速览 </h2>{data.slice(3, 8).map((a, i) => <Link key={a.id} to={'/posts/' + a.id} className="focus-story"><span>{String(i + 1).padStart(2, '0')}</span><div><h3>{a.title}</h3><small>{a.category} · {a.publishedAt.slice(0, 10)}</small></div></Link>)}</div></section>
      <AdCard banner />
    </>}
    <div className="news-content-layout" id="latest"><section className="news-results"><div className="list-heading"><h2 className="section-heading">{params.get('q') ? '搜索结果' : category || '最新资讯'}</h2><select aria-label="发布时间排序" value={sort} onChange={e => filter('sort', e.target.value)}><option value="new">最新发布</option><option value="old">最早发布</option></select></div>
      {params.get('q') && <p className="search-result">“{params.get('q')}” 的搜索结果：{rows.length} 条 <button onClick={() => { filter('q', ''); }}>清除搜索</button></p>}
      <div className="news-list">{rows.slice((page - 1) * 8, page * 8).map(a => <article className="news-row" key={a.id}><Link className="news-thumbnail" to={'/posts/' + a.id}><img src={a.cover} alt={a.title} loading="lazy" /></Link><div><h2><Link to={'/posts/' + a.id}>{a.title}</Link></h2><p>{a.summary}</p><small><span>{a.category}</span> {a.author} | {a.publishedAt}</small></div></article>)}</div>
      {!rows.length && <p className="empty">暂无相关新闻，请尝试其他分类或关键词。</p>}
      <div className="pagination"><button disabled={page <= 1} onClick={() => filter('page', String(page - 1))}>上一页</button><span>{page} / {pages}</span><button disabled={page >= pages} onClick={() => filter('page', String(page + 1))}>下一页</button></div>
    </section><aside className="reading-aside"><h2 className="section-heading">栏目精选</h2>{categories?.map(c => <section className="category-picks" key={c}><Link className="category-label" to={'/?category=' + encodeURIComponent(c)}>{c}<span>更多 ›</span></Link>{data.filter(a => a.category === c).slice(0, 2).map(a => <Link key={a.id} to={'/posts/' + a.id}>{a.title}</Link>)}</section>)}<AdCard /></aside></div>
  </>;
}
