import ModerationNotice from '../../../../../shared/ui/ModerationNotice.jsx';
import PasswordChangeForm from '../../../../../shared/ui/PasswordChangeForm.jsx';
import { useEffect, useState } from 'react';
import { Link, Navigate, useSearchParams } from 'react-router-dom';
import { request } from '../../api/request.js';
import './reader-profile.css';
import DeleteCommentButton from '../../../../../shared/ui/DeleteCommentButton.jsx';

export default function ReaderProfile({ user, loading }) {
  if (loading) return <p className="empty">正在检查登录状态…</p>;
  if (!user) return <Navigate replace to="/login" state={{ from: '/account' }} />;
  return <ProfileContent key={user.id} user={user} />;
}

function ProfileContent({ user }) {
  const [profile, setProfile] = useState(null);
  const [comments, setComments] = useState(null);
  const [liked, setLiked] = useState(null);
  const [likeError, setLikeError] = useState('');
  const [editing, setEditing] = useState(false);
  const [params, setParams] = useSearchParams();
  const tab = ['liked', 'security'].includes(params.get('tab')) ? params.get('tab') : 'comments';
  const [error, setError] = useState('');
  const [commentError, setCommentError] = useState('');
  const [notice, setNotice] = useState('');
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    let active = true;
    request('/reader/profile').then(value => { if (active) setProfile(value); })
      .catch(exception => { if (active) setError(exception.message); });
    request('/reader/comments').then(value => { if (active) setComments(value); })
      .catch(exception => { if (active) setCommentError(exception.message); });
    request('/reader/likes').then(value => { if (active) setLiked(value); })
      .catch(exception => { if (active) setLikeError(exception.message); });
    return () => { active = false; };
  }, []);

  async function save(event) {
    event.preventDefault();
    const nickname = new FormData(event.currentTarget).get('nickname').trim();
    setSaving(true); setError(''); setNotice('');
    try {
      setProfile(await request('/reader/profile', { method: 'PUT', body: { nickname } }));
      setNotice('资料已保存'); setEditing(false);
    } catch (exception) { setError(exception.message); }
    finally { setSaving(false); }
  }

  return <div className="reader-profile">
    <Link className="reader-profile-back" to="/">← 返回新闻首页</Link>
    <div className="reader-profile-layout">
      <aside className="reader-profile-info">
        <div className="reader-profile-identity"><span className="reader-profile-avatar" aria-hidden="true">{Array.from(profile?.nickname || user.username)[0]?.toUpperCase()}</span>
          <div><h1>{profile?.nickname || user.username}</h1><p>@{user.username}</p></div>
        </div>
        {error && <p role="alert">{error}</p>}
        {!profile && !error && <p className="reader-profile-muted">正在加载资料…</p>}
        {profile && <>
          <p className="reader-profile-contact">{profile.contact || '未登记联系方式'}</p>
          {editing ? <form onSubmit={save}><label>昵称<input name="nickname" defaultValue={profile.nickname} required maxLength={40} autoComplete="nickname" /></label>
            <div className="reader-profile-save"><button type="button" className="reader-profile-cancel" disabled={saving} onClick={() => setEditing(false)}>取消</button><button disabled={saving}>{saving ? '保存中…' : '保存资料'}</button></div>
          </form> : <button className="reader-profile-edit" onClick={() => { setEditing(true); setNotice(''); }}>编辑资料</button>}
        </>}
        {notice && <p className="reader-profile-notice" role="status">{notice}</p>}
      </aside>
      <section className="reader-profile-activity" aria-label="个人互动">
        <nav className="reader-profile-tabs" aria-label="互动记录">
          <button aria-pressed={tab === 'comments'} onClick={() => setParams({ tab: 'comments' })}>我的评论{comments?.length > 0 && <span>{comments.length}</span>}</button>
          <button aria-pressed={tab === 'liked'} onClick={() => setParams({ tab: 'liked' })}>我的点赞{liked?.length > 0 && <span>{liked.length}</span>}</button>
          <button aria-pressed={tab === 'security'} onClick={() => setParams({ tab: 'security' })}>账号安全</button>
        </nav>
        {tab === 'security' ? <PasswordChangeForm request={request} /> : tab === 'comments' ? commentError ? <p role="alert">{commentError}</p> : comments === null ? <p className="reader-profile-empty">正在加载评论…</p> : comments.length ? <ul className="reader-profile-items">{comments.map(comment => <li key={comment.id}>
          {comment.hidden && <ModerationNotice kind="评论" />}
                    {comment.hidden && <ModerationNotice kind="评论" />}
          <div className="reader-comment-heading"><time dateTime={comment.createdAt}>{new Date(comment.createdAt).toLocaleString('zh-CN')}</time>
            <DeleteCommentButton onDelete={async () => {
              await request('/comments/' + comment.id, { method: 'DELETE' });
              setComments(current => current.filter(row => row.id !== comment.id));
            }} />
          </div><p className="reader-own-comment">{comment.body}</p>
          <Link className="reader-comment-source" to={'/posts/' + comment.articleId}>查看原文 · {comment.title}</Link>
        </li>)}</ul> : <p className="reader-profile-empty">还没有发表过评论。<Link to="/">去看看新闻</Link></p>
        : likeError ? <p role="alert">{likeError}</p> : liked === null ? <p className="reader-profile-empty">正在加载点赞…</p> : liked.length ? <ul className="reader-profile-items">{liked.map(article => <li key={article.id}>
          <Link className="reader-liked-article" to={'/posts/' + article.id}>{article.cover && <img src={article.cover} alt="" loading="lazy" />}<span><strong>{article.title}</strong><small>{article.category}</small></span></Link>
        </li>)}</ul> : <p className="reader-profile-empty">还没有点赞的新闻。<Link to="/">去看看新闻</Link></p>}
      </section>
    </div>
  </div>;
}
