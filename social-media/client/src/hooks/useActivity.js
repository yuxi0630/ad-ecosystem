import { useEffect, useState } from 'react';
import { getData, mutate } from '../api/business.js';

export function useActivity(user) {
  const [comments, setComments] = useState([]);
  const [posts, setPosts] = useState([]);
  const [profile, setProfile] = useState({ name: user?.nickname || '拾光访客', bio: user?.bio || '' });

  useEffect(() => {
    let active = true;
    getData('comments').then(rows => { if (active) setComments(rows); }).catch(() => {});
    return () => { active = false; };
  }, []);

  async function saveProfile(name, bio) {
    const result = await mutate('profile', { name, bio });
    setProfile({ name: result.nickname, bio: result.bio });
    return true;
  }

  async function addComment(postId, body) {
    await mutate('comments', { postId, body });
    setComments(await getData('comments'));
    return true;
  }

  async function removeComment(id) {
    await mutate('comments/' + encodeURIComponent(id), undefined, 'DELETE');
    setComments(current => current.filter(comment => comment.id !== id));
    return true;
  }

  async function publishPost(body, category, cover) {
    const post = await mutate('posts', { body, category, cover });
    setPosts(current => [post, ...current]);
    return post.id;
  }

  return { comments, posts, user, profile, saveProfile, addComment, removeComment, publishPost };
}
