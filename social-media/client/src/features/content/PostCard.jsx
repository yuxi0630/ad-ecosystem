import { useState } from 'react';
import CommentSection from './CommentSection.jsx';
import { Link } from 'react-router-dom';
import Icon from '../../components/Icon.jsx';
export default function PostCard({ post, expanded = false, reaction = {}, onToggle, onShare, activity }) {
  const [commentsOpen, setCommentsOpen] = useState(expanded);
  const comments = activity.comments.filter(comment => comment.postId === post.id);
  return <article className="post-card">
    <div className="post-author"><div className={'avatar ' + (post.authoredLocally ? 'account-avatar' : 'avatar-' + post.author.codePointAt(0) % 4)} aria-hidden="true">{Array.from(post.author)[0]}</div><div className="author-meta"><strong>{post.author}</strong><small>{post.publishedAt}</small></div><Link className="category-chip" to={'/?category=' + encodeURIComponent(post.category)}><Icon name="topic" size={14} />{post.category}</Link></div>
    <div className="post-content">{!post.authoredLocally && <h2><Link to={'/posts/' + post.id}>{post.title}</Link></h2>}
      {expanded ? post.body.split('\n').map((p, i) => <p key={i}>{p}</p>) : <p className={post.authoredLocally ? 'local-post-text' : undefined}>{post.summary} <Link className="expand-link" to={'/posts/' + post.id}>{post.authoredLocally && post.body.length <= 140 ? '查看详情' : '展开全文'}</Link></p>}
      {post.cover && <Link to={'/posts/' + post.id} className="post-image"><img src={post.cover} alt={post.title} loading="lazy" /></Link>}
    </div>
    <div className="post-actions"><button onClick={() => onShare(post)}><Icon name="share" size={17} />分享</button><button aria-expanded={commentsOpen} aria-controls={commentsOpen ? "comments-" + post.id : undefined} onClick={() => setCommentsOpen(open => !open)}><Icon name="comment" size={17} />评论{comments.length > 0 && " " + comments.length}</button><button aria-pressed={Boolean(reaction.saved)} onClick={() => onToggle(post.id, 'saved')}><Icon name="bookmark" size={17} />{reaction.saved ? '已收藏' : '收藏'}</button><button aria-pressed={Boolean(reaction.liked)} onClick={() => onToggle(post.id, 'liked')}><Icon name="heart" size={18} />{reaction.liked ? '已赞' : '点赞'}</button></div>
    {commentsOpen && <CommentSection postId={post.id} comments={comments} activity={activity} />}
  </article>;
}
