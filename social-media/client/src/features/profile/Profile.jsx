import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import PasswordChangeForm from '../../../../../shared/ui/PasswordChangeForm.jsx';
import { request } from '../../api/request.js';
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useResource } from '../../hooks/useResource.js';
import Icon from '../../components/Icon.jsx';
import SideNav from '../../components/SideNav.jsx';
import ProfilePost from './ProfilePost.jsx';

const sections = [
  ['posts', '我的动态'],
  ['saved', '我的收藏'],
  ['liked', '我的点赞'],
  ['comments', '我的评论'],
  ['security', '账号安全'],
];

const emptyMessages = {
  posts: ['home', '还没有发布动态。'],
  saved: ['bookmark', '还没有收藏的动态。'],
  liked: ['heart', '还没有点赞的动态。'],
  comments: ['comment', '还没有发表过评论。'],
};

export default function Profile({ activity, reactions }) {
  const { data: loadedArticles, error } = useResource('articles');
  const articles = loadedArticles?.filter(post => !activity.deletedPostIds.includes(post.id));
  const { data: categories } = useResource('content-categories');
  const posts = articles ? [...activity.posts, ...articles.filter(article => !activity.posts.some(post => post.id === article.id))] : activity.posts.length ? activity.posts : null;
  const [params] = useSearchParams();
  const tab = sections.some(([key]) => key === params.get('tab')) ? params.get('tab') : 'posts';
  const [editing, setEditing] = useState(false);
  const [message, setMessage] = useState('');
  const { profile } = activity;
  const comments = activity.comments.filter(comment => comment.ownerId === activity.user.id);
  const { data: loadedOwnPosts, error: ownPostError } = useResource('reader/posts', activity.posts);
  const ownPosts = (loadedOwnPosts || activity.posts).filter(post => !activity.deletedPostIds.includes(post.id));
  const saved = (posts || []).filter(post => reactions[post.id]?.saved);
  const liked = (posts || []).filter(post => reactions[post.id]?.liked);
  const items = { posts: ownPosts, saved, liked }[tab];
  const counts = { posts: ownPosts.length, comments: comments.length, saved: saved.length, liked: liked.length };
  const [emptyIcon, emptyMessage] = emptyMessages[tab] || ['', ''];
  const needsArticles = tab === 'posts' || tab === 'saved' || tab === 'liked';
  const activityError = tab === 'posts' ? ownPostError : error;
  const loading = tab === 'posts' ? !loadedOwnPosts && !ownPostError : needsArticles && !articles && !error;

  async function submit(event) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    if (!fields.get('name').trim()) {
      setMessage('请输入昵称。');
      return;
    }
    try {
      await activity.saveProfile(fields.get('name'), fields.get('bio'));
    } catch (error) {
      setMessage(error.message);
      return;
    }
    setEditing(false);
    setMessage('资料已保存。');
  }

  return (
    <div className="social-layout profile-layout">
      <SideNav categories={categories} current="profile" />
      <div className="profile-page">
        <section className="profile-overview" aria-labelledby="profile-title">
          <div className="profile-identity">
            <span className="avatar profile-avatar" aria-hidden="true">{Array.from(profile.name)[0]}</span>
            <div>
              <h1 id="profile-title">{profile.name}</h1>
              {activity.user.username && <p>@{activity.user.username}</p>}
            </div>
          </div>
          {profile.bio && <p className="profile-bio">{profile.bio}</p>}
          {editing ? (
            <form className="profile-form" onSubmit={submit}>
              <label>昵称<input name="name" defaultValue={profile.name} required maxLength={24} /></label>
              <label>个人简介<textarea name="bio" defaultValue={profile.bio} rows={3} maxLength={100} /></label>
              <div className="profile-form-actions">
                <button className="activity-secondary" type="button" onClick={() => { setEditing(false); setMessage(''); }}>取消</button>
                <button className="activity-primary">保存资料</button>
              </div>
            </form>
          ) : (
            <div className="profile-account-actions">
              <button className="profile-edit" onClick={() => { setEditing(true); setMessage(''); }}><Icon name="edit" size={15} />编辑资料</button>
            </div>
          )}
          <p className="activity-message" role="status">{message}</p>
        </section>
        <section className="profile-activity" aria-label="我的互动">
          <nav className="profile-tabs" aria-label="互动记录">
            {sections.map(([key, label]) => (
              <Link key={key} to={'/profile?tab=' + key} aria-current={tab === key ? 'page' : undefined}>
                {label}{counts[key] > 0 && <span>{counts[key]}</span>}
              </Link>
            ))}
          </nav>
          {tab === 'security' && <PasswordChangeForm request={request} />}
          {needsArticles && activityError && <p className="error" role="alert">{activityError}</p>}
          {loading && <p className="profile-loading" role="status">正在加载图文…</p>}
          {tab === 'comments' && comments.length > 0 && (
              <ul className="profile-items">
                {comments.map(comment => {
                  const post = posts?.find(item => item.id === comment.postId);
                  return <li key={comment.id}>
                    {comment.hidden && <ModerationNotice kind="评论" />}
                    <p className="comment-body">{comment.body}</p>
                    <small>{new Date(comment.createdAt).toLocaleString('zh-CN')}</small>
                    {post && <Link to={'/posts/' + post.id}>查看原文 · {post.title}</Link>}
                  </li>;
                })}
              </ul>
          )}
          {items?.length > 0 && (
              <ul className="profile-items profile-post-list">
                {items.map(post => <li key={post.id}><ProfilePost post={post} activity={activity} /></li>)}
              </ul>
          )}
          {counts[tab] === 0 && !loading && !(needsArticles && activityError) && (
            <div className="profile-empty">
              <span className="profile-empty-icon"><Icon name={emptyIcon} /></span>
              <div>
                <p>{emptyMessage}</p>
                {tab === 'posts' && <Link to="/compose">发布第一条动态</Link>}
              </div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
