import { useState } from 'react';

const storageKey = 'social-demo-activity';
const initialActivity = {
  profiles: {},
  comments: [],
  posts: [],
};

function readActivity() {
  try {
    const stored = JSON.parse(localStorage.getItem(storageKey));
    return {
      profiles: stored?.profiles || (stored?.profile ? { demo: stored.profile } : {}),
      comments: Array.isArray(stored?.comments) ? stored.comments.map(comment => ({
        ownerId: 'demo', author: stored.profile?.name || '拾光访客', ...comment,
      })) : [],
      posts: Array.isArray(stored?.posts) ? stored.posts.map(post => ({ ownerId: 'demo', ...post })) : [],
    };
  } catch {
    return initialActivity;
  }
}

export function useActivity(user) {
  const [activity, setActivity] = useState(readActivity);
  const profile = activity.profiles[user?.id] || { name: user?.nickname || '拾光访客', bio: '' };

  function save(next) {
    try {
      localStorage.setItem(storageKey, JSON.stringify(next));
      setActivity(next);
      return true;
    } catch {
      return false;
    }
  }

  function saveProfile(name, bio) {
    const profile = { name: name.trim(), bio: bio.trim() };
    if (!user || !profile.name || profile.name.length > 24 || profile.bio.length > 100) return false;
    const current = readActivity();
    return save({ ...current, profiles: { ...current.profiles, [user.id]: profile } });
  }

  function addComment(postId, text) {
    const body = text.trim();
    if (!user || !body || body.length > 300) return false;
    const current = readActivity();
    const comment = { id: crypto.randomUUID(), postId, body, ownerId: user.id, author: profile.name, createdAt: new Date().toISOString() };
    return save({ ...current, comments: [comment, ...current.comments] });
  }

  function removeComment(id) {
    const current = readActivity();
    if (!user || !current.comments.some(comment => comment.id === id && comment.ownerId === user.id)) return false;
    return save({ ...current, comments: current.comments.filter(comment => comment.id !== id) });
  }


  function publishPost(text, category, cover) {
    const body = text.trim();
    if (!user || !body || body.length > 500 || !category) return false;

    const current = readActivity();
    const lastId = current.posts.reduce((max, post) => Math.max(max, post.id), 0);
    const id = Math.max(Date.now(), lastId + 1);
    const publishedAt = new Intl.DateTimeFormat('sv-SE', {
      timeZone: 'Asia/Shanghai',
      dateStyle: 'short',
      timeStyle: 'short',
    }).format(new Date(id));
    const post = {
      id,
      title: body.split(/\r?\n/, 1)[0].slice(0, 36),
      body,
      summary: body.length > 140 ? body.slice(0, 140) + '…' : body,
      category,
      cover,
      author: profile.name,
      ownerId: user.id,
      publishedAt,
      authoredLocally: true,
    };
    return save({ ...current, posts: [post, ...current.posts] }) ? id : false;
  }

  return { ...activity, user, profile, saveProfile, addComment, removeComment, publishPost };
}
