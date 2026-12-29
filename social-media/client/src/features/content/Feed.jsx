import { useState } from 'react';
import { Link, Navigate, useParams, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import Icon from '../../components/Icon.jsx';
import PostCard from './PostCard.jsx';
import BackLink from '../../components/BackLink.jsx';
import SideNav from '../../components/SideNav.jsx';
import AdCard from '../advertising/AdCard.jsx';
import '../../../../../shared/ui/dialog-dismiss.css';
export default function Feed({ detail = false, activity, reactions, toggle }) {
  const { data: loadedArticles, error } = useResource('articles', reactions);
  const articles = loadedArticles?.filter(post => !activity.deletedPostIds.includes(post.id));
  const data = articles ? [...activity.posts, ...articles.filter(article => !activity.posts.some(post => post.id === article.id))] : activity.posts.length ? activity.posts : null;
  const { id } = useParams();
  const { data: detailPost, error: detailError } = useResource(detail ? 'articles/' + id : null, reactions);
  const { data: categories } = useResource('content-categories');
  const [params, setParams] = useSearchParams();
  const [share, setShare] = useState(null);
  const category = params.get('category') || '';
  const topic = params.get('topic') || '';
  const home = !detail && !category && !topic && !params.get('q');
  const sort = params.get('sort') || 'new';
  const q = params.get('q') || '';
  function filter(key, value) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value); else next.delete(key);
    if (key !== 'page') next.delete('page');
    setParams(next);
  }
  const rows = (data || []).filter(p => (!category || p.category === category) && (!topic || p.tags?.includes(topic))
    && (p.title + p.summary + p.author + p.category + (p.tags || []).join(' ')).includes(q))
    .sort((a, b) => sort === 'hot' ? (b.likeCount || 0) - (a.likeCount || 0)
      : sort === 'old' ? a.publishedAt.localeCompare(b.publishedAt) : b.publishedAt.localeCompare(a.publishedAt));
  const pages = Math.max(1, Math.ceil(rows.length / 6));
  const page = Math.max(1, Math.min(pages, Number(params.get('page')) || 1));
  const post = detailPost?.id === Number(id) && !activity.deletedPostIds.includes(Number(id)) ? detailPost : null;
  const topicCounts = new Map();
  for (const item of data || []) {
    for (const tag of new Set(item.tags || [])) topicCounts.set(tag, (topicCounts.get(tag) || 0) + 1);
  }
  const rankedTopics = [...topicCounts].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0], 'zh-CN')).slice(0, 8);
  if (!detail && params.get('view') === 'saved') return <Navigate replace to="/profile?tab=saved" />;

  return <div className="social-layout">
    <SideNav categories={categories} current={home ? 'home' : category} />
    <section className="feed-column" aria-label="图文动态">
      <AdCard slot="banner" category={category} />
      {detail ? <div className="feed-detail-heading"><BackLink /><h1>动态详情</h1></div> : (
        <div className="feed-toolbar">
          <h1>{topic ? '#' + topic : q ? '搜索结果' : category ? category + '频道' : '全部动态'}</h1>
          <div className="feed-order" role="group" aria-label="发布时间排序">
            <button type="button" aria-pressed={sort === 'new'} onClick={() => filter('sort', '')}>最新</button>
            <button type="button" aria-pressed={sort === 'old'} onClick={() => filter('sort', 'old')}>最早</button>
            <button type="button" aria-pressed={sort === 'hot'} onClick={() => filter('sort', 'hot')}>热门</button>
          </div>
        </div>
      )}
      {q && <div className="filter-summary">与“{q}”相关的 {rows.length} 条动态 <button onClick={() => filter('q', '')}>清除搜索</button></div>}
      {(detail ? detailError : error) && <p className="error" role="alert">{detail ? detailError : error}</p>}{(detail ? !post && !detailError && !activity.deletedPostIds.includes(Number(id)) : !articles && !error) && <p className="empty">正在加载动态…</p>}
      {detail ? <>{post ? <PostCard key={post.id} post={post} activity={activity} expanded reaction={reactions[post.id]} onToggle={toggle} onShare={setShare} /> : (detailError || activity.deletedPostIds.includes(Number(id))) && <p className="empty">这条动态不存在。<Link to="/">返回首页</Link></p>}<AdCard category={post?.category} /></> : <>
        {rows.slice((page - 1) * 6, page * 6).map((p, i) => <div key={p.id}><PostCard post={p} activity={activity} reaction={reactions[p.id]} onToggle={toggle} onShare={setShare} />{i === 2 && <AdCard category={p.category} />}</div>)}
        {data && !rows.length && <section className="empty"><Icon name="search" size={28} /><h2>没有找到相关内容</h2><p>换一个关键词，或浏览其他频道。</p><Link to="/">浏览首页</Link></section>}
        {rows.length > 0 && <div className="pagination"><button disabled={page <= 1} onClick={() => filter('page', String(page - 1))}>上一页</button><span>{page} / {pages}</span><button disabled={page >= pages} onClick={() => filter('page', String(page + 1))}>下一页</button></div>}
      </>}
    </section>
    <aside className="right-rail"><AdCard slot="sidebar" category={post?.category || category} /><section className="rail-card topic-card"><div className="rail-heading"><h2>话题榜</h2><Icon name="topic" size={18} /></div>
      <ol className="topic-list">{rankedTopics.map(([name, count], i) => <li key={name}><Link className="topic-row" to={'/?topic=' + encodeURIComponent(name)}><span className="topic-rank">{i + 1}</span><strong>{name}</strong><small>{count} 篇动态</small></Link></li>)}</ol>
      </section>
      <section className="rail-card"><div className="rail-heading"><h2>值得一看</h2></div>{articles?.filter(p => p.id !== post?.id).slice(0, 3).map(p => <Link className="discovery-row" key={p.id} to={'/posts/' + p.id}><div><span>{p.title}</span><small>{p.author}</small></div>{p.cover && <img src={p.cover} alt="" loading="lazy" />}</Link>)}</section>

    </aside>
    {share && <div className="overlay" onClick={e => { if (e.target === e.currentTarget) setShare(null); }} onKeyDown={e => { if (e.key === 'Escape') setShare(null); }}>
      <section className="modal" role="dialog" aria-modal="true" aria-label="分享动态">
        <div className="dialog-heading">
          <h2>分享动态</h2>
          <button className="dialog-dismiss" type="button" aria-label="关闭" onClick={() => setShare(null)}>×</button>
        </div>
        <p>{share.title}</p>
        <label>动态链接<input readOnly autoFocus value={window.location.origin + '/posts/' + share.id} onFocus={e => e.target.select()} /></label>
      </section>
    </div>}
  </div>;
}
