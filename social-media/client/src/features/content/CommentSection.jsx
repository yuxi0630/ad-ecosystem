import { useState } from 'react';
import { Link } from 'react-router-dom';

export default function CommentSection({ postId, comments, activity }) {
  const [draft, setDraft] = useState('');
  const [message, setMessage] = useState('');
  const [pendingDelete, setPendingDelete] = useState(null);

  async function submit(event) {
    event.preventDefault();
    if (!draft.trim()) return;
    try {
      if (!await activity.addComment(postId, draft)) throw new Error('评论保存失败，请重试。');
    } catch (error) {
      setMessage(error.message);
      return;
    }
    setDraft('');
    setMessage('评论已发布。');
  }

  async function remove(id) {
    try {
      if (!await activity.removeComment(id)) throw new Error('删除失败，请重试。');
    } catch (error) {
      setMessage(error.message);
      return;
    }
    setPendingDelete(null);
    setMessage('评论已删除。');
  }

  return (
    <section className="comment-section" id={'comments-' + postId} aria-label="动态评论">
      <h3>评论（{comments.length}）</h3>
      {activity.user ? <form className="comment-form" onSubmit={submit}>
        <label htmlFor={'comment-' + postId}>以 {activity.profile.name} 的身份评论</label>
        <textarea id={'comment-' + postId} value={draft} onChange={e => setDraft(e.target.value)}
          rows={3} maxLength={300} placeholder="写下你的想法" required />
        <div className="comment-form-actions">
          <small>{draft.length} / 300</small>
          <button className="activity-primary" disabled={!draft.trim()}>发表评论</button>
        </div>
      </form> : <Link className="activity-text" to="/login" state={{ from: '/posts/' + postId }}>登录后发表评论</Link>}
      <p className="activity-message" role="status">{message}</p>
      {comments.length === 0 ? <p className="activity-empty">还没有评论。</p> : (
        <ul className="comment-list">
          {comments.map(comment => (
            <li key={comment.id}>
              <div className="comment-meta">
                <strong>{comment.ownerId && comment.ownerId === activity.user?.id ? activity.profile.name : comment.author || '拾光访客'}</strong>
                <time dateTime={comment.createdAt}>{new Date(comment.createdAt).toLocaleString('zh-CN')}</time>
              </div>
              <p className="comment-body">{comment.body}</p>
              {comment.ownerId && comment.ownerId === activity.user?.id && (pendingDelete === comment.id ? (
                <div className="comment-delete">
                  <button type="button" onClick={() => remove(comment.id)}>确认删除</button>
                  <button type="button" onClick={() => setPendingDelete(null)}>取消</button>
                </div>
              ) : (
                <button type="button" className="activity-text" onClick={() => setPendingDelete(comment.id)}>删除</button>
              ))}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
