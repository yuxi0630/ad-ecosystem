import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import { Link } from 'react-router-dom';
import Icon from '../../components/Icon.jsx';
import PostMenu from '../content/PostMenu.jsx';
import './profile-post.css';

export default function ProfilePost({ post, activity }) {
  const own = post.ownerId === activity.user.id;
  const url = '/posts/' + post.id;
  return <article className="profile-post-card">
    {post.hidden && <ModerationNotice />}
    <div className="profile-post-heading"><span className="profile-post-category">{post.category}</span>
      <time dateTime={post.publishedAt.replace(' ', 'T')}>{post.publishedAt}</time>
      {own && <PostMenu onDelete={() => activity.removePost(post.id)} />}
    </div>
    <Link className="profile-post-content" to={url}>
      <div><h2>{post.title}</h2>{post.summary && post.summary !== post.title && <p>{post.summary}</p>}</div>
      {post.cover && <img src={post.cover} alt="" loading="lazy" />}
    </Link>
    <div className="profile-post-footer"><span>{own ? '我发布的动态' : post.author}</span>
      <div><span><Icon name="heart" size={14} />{post.likeCount || 0}</span>
        <span><Icon name="comment" size={14} />{activity.comments.filter(comment => comment.postId === post.id).length}</span>
        <Link to={url}>查看动态<Icon name="chevron" size={13} /></Link></div>
    </div>
  </article>;
}
