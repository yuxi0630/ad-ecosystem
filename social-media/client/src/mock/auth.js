const accountsKey = 'shiguang-accounts';
const sessionKey = 'shiguang-session';
const demoUser = { id: 'demo', username: 'demo', nickname: '拾光用户', role: 'MEMBER' };

async function hashPassword(id, password) {
  const bytes = new TextEncoder().encode(id + ':' + password);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest), byte => byte.toString(16).padStart(2, '0')).join('');
}

export async function mockAuth(path, method, body) {
  if (path === '/auth/session' && method === 'GET') {
    return { user: JSON.parse(sessionStorage.getItem(sessionKey) || 'null') };
  }
  if (path === '/auth/logout' && method === 'POST') {
    sessionStorage.removeItem(sessionKey);
    return { user: null };
  }
  const username = (body.username || '').trim().toLowerCase();
  const accounts = JSON.parse(localStorage.getItem(accountsKey) || '[]');
  let user;
  if (path === '/auth/register' && method === 'POST') {
    if (!/^[a-z0-9_]{3,24}$/.test(username)) throw new Error('用户名须为 3–24 位字母、数字或下划线。');
    const nickname = (body.nickname || '').trim();
    if (!nickname || nickname.length > 24) throw new Error('请输入 1–24 字的昵称。');
    if ((body.password || '').length < 6 || body.password.length > 64) throw new Error('请输入 6–64 位演示密码。');
    const id = crypto.randomUUID();
    const passwordHash = await hashPassword(id, body.password);
    const latest = JSON.parse(localStorage.getItem(accountsKey) || '[]');
    if (username === demoUser.username || latest.some(account => account.username === username)) {
      throw new Error('这个用户名已注册。');
    }
    user = { id, username, nickname, role: 'MEMBER' };
    localStorage.setItem(accountsKey, JSON.stringify([...latest, { ...user, passwordHash }]));
  } else if (path === '/auth/login' && method === 'POST') {
    const account = accounts.find(item => item.username === username);
    if (username === demoUser.username && body.password === 'demo123') {
      user = demoUser;
    } else if (account && account.passwordHash === await hashPassword(account.id, body.password)) {
      user = { id: account.id, username: account.username, nickname: account.nickname, role: account.role };
    } else {
      throw new Error('用户名或密码错误。');
    }
  } else {
    throw new Error('认证接口不存在。');
  }
  sessionStorage.setItem(sessionKey, JSON.stringify(user));
  return { user };
}
