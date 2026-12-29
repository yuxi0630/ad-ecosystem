/** Published news and administrator previews share the same reading layout. */
export default function NewsArticleContent({ article, footer }) {
  const body = article.body?.trim() || '';
  const content = body.startsWith(article.summary + ' ') ? body.slice(article.summary.length).trim() : body;
  const [lead, ...paragraphs] = content.split(/\n+/).filter(Boolean);

  return <>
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
      {footer}
    </div>
  </>;
}
