import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import DeleteCommentButton from '../../../../../shared/ui/DeleteCommentButton.jsx';
import '../../../../../shared/ui/discussion-panel.css';

export default function CommentSection({ postId, comments, activity }) {
  const [draft, setDraft] = useState('');
  const [message, setMessage] = useState('');

  async function submit(event) {
    event.preventDefault();
    if (!draft.trim()) return;
    try {
      await activity.addComment(postId, draft);
    } catch (error) {
      setMessage(error.message);
      return;
    }
    setDraft('');
    setMessage('评论已发布。');
  }

  return (
    <section className="comment-section discussion-panel" id={'comments-' + postId} aria-label="动态评论">
      <h3>评论<span className="discussion-count">{comments.length}</span></h3>
      {activity.user ? <form className="comment-form discussion-form" onSubmit={submit}>
        <label htmlFor={'comment-' + postId}>以 {activity.profile.name} 的身份评论</label>
        <textarea id={'comment-' + postId} value={draft} onChange={e => setDraft(e.target.value)}
          rows={3} maxLength={300} placeholder="写下你的想法" required />
        <div className="comment-form-actions discussion-actions">
          <small>{draft.length} / 300</small>
          <button className="activity-primary" disabled={!draft.trim()}>发表评论</button>
        </div>
      </form> : <Link className="activity-text" to="/login" state={{ from: '/posts/' + postId }}>登录后发表评论</Link>}
      {message && <p className="activity-message" role="status">{message}</p>}
      {comments.length === 0 ? <p className="discussion-empty">暂无评论，来分享你的看法吧</p> : (
        <ul className="comment-list">
          {comments.map(comment => (
            <li key={comment.id}>
              {comment.hidden && <ModerationNotice kind="评论" />}
              <div className="comment-meta discussion-meta">
                <strong>{comment.ownerId && comment.ownerId === activity.user?.id ? activity.profile.name : comment.author || '拾光访客'}</strong>
                <time dateTime={comment.createdAt}>{new Date(comment.createdAt).toLocaleString('zh-CN')}</time>
              {comment.ownerId && comment.ownerId === activity.user?.id && <DeleteCommentButton onDelete={async () => {
                await activity.removeComment(comment.id);
                setMessage('评论已删除。');
              }} />}
              </div><p className="comment-body discussion-body">{comment.body}</p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
