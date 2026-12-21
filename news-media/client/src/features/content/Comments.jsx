import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import { request } from '../../api/request.js';

export default function Comments({ articleId, user }) {
  const path = 'articles/' + articleId + '/comments';
  const { data, error } = useResource(path);
  const [updated, setUpdated] = useState(null);
  const [submitError, setSubmitError] = useState('');
  const [pending, setPending] = useState(false);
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
    } catch (exception) {
      setSubmitError(exception.status === 401 ? '登录状态已失效，评论未发布。' : exception.message);
    } finally {
      setPending(false);
    }
  }

  return <section className="reader-comments" aria-labelledby="comments-title">
    <h2 id="comments-title">评论{(data || updated) && <span className="reader-comment-count">{comments.length}</span>}</h2>
    {user ? <form onSubmit={submit}>
      <label>发表评论<textarea name="body" required maxLength={300} rows={3} /></label>
      <button disabled={pending}>发布评论</button>
    </form> : <p className="reader-comment-signin">请先 <Link to="/login" state={{ from: pathname + search }}>登录</Link> 后发表评论</p>}
    {(submitError || error) && <p role="alert">{submitError || '评论暂时无法加载。'}</p>}
    {data && comments.length === 0 && <p>还没有评论。</p>}
    {comments.map(comment => <article key={comment.id}>
      <strong>{comment.author}</strong>
      <time dateTime={comment.createdAt}>{new Date(comment.createdAt).toLocaleString('zh-CN')}</time>
      <p>{comment.body}</p>
    </article>)}
  </section>;
}
