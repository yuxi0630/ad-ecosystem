import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import { useState } from 'react';
import CommentSection from './CommentSection.jsx';
import { Link } from 'react-router-dom';
import Icon from '../../components/Icon.jsx';
import PostMenu from './PostMenu.jsx';
export default function PostCard({ post, expanded = false, reaction = {}, onToggle, onShare, activity }) {
  const [commentsOpen, setCommentsOpen] = useState(expanded);
  const comments = activity.comments.filter(comment => comment.postId === post.id);
  const detailUrl = '/posts/' + post.id;
  const memberPost = post.ownerId != null;
  const showFullText = expanded || post.body.length <= 140;
  const showTitle = !memberPost && post.title && (expanded || !showFullText);
  const initials = Array.from(post.author).slice(0, memberPost ? 1 : 2).join('');
  return <article className="post-card">
    {post.hidden && <ModerationNotice />}
    <div className="post-author">
      <div className={'avatar ' + (memberPost ? 'account-avatar' : 'avatar-' + Array.from(post.author).reduce((sum, char) => sum + char.codePointAt(0), 0) % 4)} aria-hidden="true">{initials}</div>
      <div className="author-meta">
        <strong title={post.authorBio || undefined}>{post.author}</strong>
        <small>{expanded ? post.publishedAt : <Link className="post-permalink" to={detailUrl}
          aria-label={post.publishedAt + ' · 查看动态详情'}>{post.publishedAt}</Link>}</small>
      </div>
      <Link className="category-chip" to={'/?category=' + encodeURIComponent(post.category)}><Icon name="topic" size={14} />{post.category}</Link>
      {activity.user?.id === post.ownerId && <PostMenu onDelete={() => activity.removePost(post.id)} />}
    </div>
    <div className="post-content">
      {showTitle && <h2>{expanded ? post.title : <Link to={detailUrl}>{post.title}</Link>}</h2>}
      {showFullText ? post.body.split('\n').filter(Boolean).map((p, i) => <p key={i}>{p}</p>) : <p className={memberPost ? 'local-post-text' : undefined}>{post.summary} <Link className="expand-link" to={detailUrl}>展开全文</Link></p>}
      {post.tags?.length > 0 && <p className="post-topics">{post.tags.map(tag => <Link key={tag} to={'/?topic=' + encodeURIComponent(tag)}>#{tag} </Link>)}</p>}
      {post.cover && <Link to={detailUrl} className="post-image"><img src={post.cover} alt={post.title || '动态配图'} loading="lazy" /></Link>}
    </div>
    <div className="post-actions"><button onClick={() => onShare(post)}><Icon name="share" size={17} />分享</button><button aria-expanded={commentsOpen} aria-controls={commentsOpen ? "comments-" + post.id : undefined} onClick={() => setCommentsOpen(open => !open)}><Icon name="comment" size={17} />评论{comments.length > 0 && " " + comments.length}</button><button aria-pressed={Boolean(reaction.saved)} onClick={() => onToggle(post.id, 'saved')}><Icon name="bookmark" size={17} />{reaction.saved ? '已收藏' : '收藏'}{post.saveCount > 0 && ' ' + post.saveCount.toLocaleString('zh-CN')}</button><button aria-pressed={Boolean(reaction.liked)} onClick={() => onToggle(post.id, 'liked')}><Icon name="heart" size={18} />{reaction.liked ? '已赞' : '点赞'}{post.likeCount > 0 && ' ' + post.likeCount.toLocaleString('zh-CN')}</button></div>
    {commentsOpen && <CommentSection postId={post.id} comments={comments} activity={activity} />}
  </article>;
}
