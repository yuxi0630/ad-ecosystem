import { useEffect, useState } from 'react';
import { getData, mutate } from '../api/business.js';

export function useActivity(user) {
  const [comments, setComments] = useState([]);
  const [posts, setPosts] = useState([]);
  const [deletedPostIds, setDeletedPostIds] = useState([]);
  const [profile, setProfile] = useState({ name: user?.nickname || '拾光访客', bio: user?.bio || '' });

  useEffect(() => {
    let active = true;
    getData('comments').then(rows => { if (active) setComments(rows); }).catch(() => {});
    return () => { active = false; };
  }, []);

  async function saveProfile(name, bio) {
    const result = await mutate('profile', { name, bio });
    setProfile({ name: result.nickname, bio: result.bio });
  }

  async function addComment(postId, body) {
    await mutate('comments', { postId, body });
    setComments(await getData('comments'));
  }

  async function removeComment(id) {
    await mutate('comments/' + encodeURIComponent(id), undefined, 'DELETE');
    setComments(current => current.filter(comment => comment.id !== id));
  }

  async function publishPost(body, category, cover) {
    const post = await mutate('posts', { body, category, cover });
    setPosts(current => [post, ...current]);
    return post.id;
  }

  async function removePost(id) {
    await mutate('posts/' + encodeURIComponent(id), undefined, 'DELETE');
    setDeletedPostIds(current => [...current, id]);
    setPosts(current => current.filter(post => post.id !== id));
    setComments(current => current.filter(comment => comment.postId !== id));
  }

  return { comments, posts, deletedPostIds, user, profile, saveProfile, addComment, removeComment, publishPost, removePost };
}
