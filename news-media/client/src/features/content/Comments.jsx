import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import { request } from '../../api/request.js';
import '../../../../../shared/ui/discussion-panel.css';
import DeleteCommentButton from '../../../../../shared/ui/DeleteCommentButton.jsx';

export default function Comments({ articleId, user }) {
  const path = 'articles/' + articleId + '/comments';
  const { data, error } = useResource(path);
  const [updated, setUpdated] = useState(null);
  const [submitError, setSubmitError] = useState('');
  const [pending, setPending] = useState(false);
  const [draft, setDraft] = useState('');
  const comments = updated ?? data ?? [];
  const { pathname, search } = useLocation();

  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const body = new FormData(form).get('body').trim();
    if (!body) return;
    setPending(true);
    setSubmitError('');
    try {
      setUpdated(await request('/' + path, { method: 'POST', body: { body } }));
      form.reset();
      setDraft('');
    } catch (exception) {
      setSubmitError(exception.status === 401 ? '登录状态已失效，评论未发布。' : exception.message);
    } finally {
      setPending(false);
    }
  }

  return <section className="reader-comments discussion-panel" aria-labelledby="comments-title">
    <h2 id="comments-title">评论{(data || updated) && <span className="discussion-count">{comments.length}</span>}</h2>
    {user ? <form className="discussion-form" onSubmit={submit}>
      <label htmlFor={'reader-comment-' + articleId}>发表评论</label>
      <textarea id={'reader-comment-' + articleId} name="body" required maxLength={300} rows={3} placeholder="写下你的看法…" value={draft} onChange={event => setDraft(event.target.value)} />
      <div className="discussion-actions"><small>{draft.length} / 300</small><button disabled={pending || !draft.trim()}>{pending ? '发布中…' : '发布评论'}</button></div>
    </form> : <p className="reader-comment-signin">请先 <Link to="/login" state={{ from: pathname + search }}>登录</Link> 后发表评论</p>}
    {(submitError || error) && <p role="alert">{submitError || '评论暂时无法加载。'}</p>}
    {data && comments.length === 0 && <p className="discussion-empty">暂无评论，来分享你的看法吧</p>}
    {comments.map(comment => <article key={comment.id}>
      {comment.hidden && <ModerationNotice kind="评论" />}
      <div className="discussion-meta"><strong>{comment.author}</strong>
      <time dateTime={comment.createdAt}>{new Date(comment.createdAt).toLocaleString('zh-CN')}</time>
      {user && comment.ownerId === user.id && <DeleteCommentButton onDelete={async () => {
        await request('/comments/' + comment.id, { method: 'DELETE' });
        setUpdated(current => (current ?? data ?? []).filter(row => row.id !== comment.id));
      }} />}
      </div><p className="discussion-body">{comment.body}</p>
    </article>)}
  </section>;
}
