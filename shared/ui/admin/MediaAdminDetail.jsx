import { useEffect, useRef, useState } from 'react';
import NewsArticleContent from '../NewsArticleContent.jsx';

export default function MediaAdminDetail({ request, id, onClose, theme }) {
  const dialog = useRef(null);
  const [content, setContent] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    dialog.current.showModal();
    let active = true;
    request('/admin/content/' + id).then(value => { if (active) setContent(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request, id]);

  return <dialog ref={dialog} className="mp-content-detail" aria-labelledby="mp-detail-title"
    onCancel={event => { event.preventDefault(); onClose(); }}>
    <header><h2 id="mp-detail-title">内容详情</h2><button autoFocus type="button" className="mp-detail-close" aria-label="关闭内容详情" onClick={onClose}>×</button></header>
    {error && <p role="alert">{error}</p>}
    {!content && !error && <p role="status">正在加载内容…</p>}
    {content && (theme === 'news' ? <article className="reading"><NewsArticleContent article={{ ...content, publishedAt: content.published }} /></article> : <article><h3>{content.title}</h3><p className="mp-detail-meta">{content.category} · {content.author} · {content.published} · {content.hidden ? '已隐藏' : '显示中'}</p>
      <div className="mp-detail-body">{content.body || content.summary}</div>
      {content.cover && <img src={content.cover} alt="内容配图" />}
    </article>)}
  </dialog>;
}
