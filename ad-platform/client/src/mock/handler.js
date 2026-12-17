const localStorage = globalThis.localStorage || {
  getItem: () => null,
  setItem: () => {}
};
const sessionStorage = globalThis.sessionStorage || {
  getItem: () => null,
  setItem: () => {},
  removeItem: () => {}
};
import { members } from './members.js';
import { seed } from './business.js';
const key = 'ad-demo-db-v1';
let db = JSON.parse(localStorage.getItem(key) || 'null') || {
  members,
  ...seed,
  accounts: []
};
const save = () => localStorage.setItem(key, JSON.stringify(db));
const fail = (message, status = 400) => {
  throw Object.assign(new Error(message), {
    status
  });
};
export async function mockRequest(path, {
  method = 'GET',
  body = {}
} = {}) {
  const url = new URL(path, 'http://mock');
  const p = url.pathname;
  let user = JSON.parse(sessionStorage.getItem('ad-demo-user') || 'null');
  if (p === '/auth/login') {
    const role = {
      admin: 'ADMIN',
      advertiser: 'ADVERTISER',
      publisher: 'PUBLISHER'
    }[body.username];
    const account = db.accounts.find(a => a.username === body.username);
    if (!role && !account) fail('演示账号为 admin / advertiser / publisher，密码 demo123');
    if (body.password !== 'demo123') fail('演示密码为 demo123');
    user = account || {
      id: role === 'ADMIN' ? 1 : role === 'ADVERTISER' ? 2 : 3,
      username: body.username,
      role,
      status: 'ACTIVE'
    };
    if (db.members.find(m => m.account_id === user.id)?.account?.status === 'DISABLED') fail('账号已停用', 403);
    sessionStorage.setItem('ad-demo-user', JSON.stringify(user));
    return user;
  }
  if (p === '/auth/register') {
    if (!['ADVERTISER', 'PUBLISHER'].includes(body.role)) fail('不允许注册管理员');
    if (db.accounts.some(a => a.username === body.username) || ['admin', 'advertiser', 'publisher'].includes(body.username)) fail('用户名已存在');
    const id = Date.now();
    db.accounts.push({
      id,
      username: body.username,
      role: body.role,
      status: 'ACTIVE'
    });
    db.members.push({
      id,
      account_id: id,
      ...Object.fromEntries(Object.entries(body.application).map(([k, v]) => [k.replace(/[A-Z]/g, c => '_' + c.toLowerCase()), v])),
      member_type: body.role,
      review_status: 'PENDING',
      status: 'ACTIVE',
      reviews: [],
      account: {
        status: 'ACTIVE'
      }
    });
    save();
    return {};
  }
  if (!user) fail('请登录', 401);
  if (db.members.find(m => m.account_id === user.id)?.account?.status === 'DISABLED') fail('账号已停用', 401);
  if (p === '/auth/me') return user;
  if (p === '/auth/logout' || p === '/auth/password') {
    sessionStorage.removeItem('ad-demo-user');
    return {};
  }
  const admin = user.role === 'ADMIN';
  if (p.startsWith('/admin/') && !admin) fail('无权限', 403);
  if (p === '/admin/members') return db.members.filter(m => (!url.searchParams.get('name') || m.member_name.includes(url.searchParams.get('name'))) && (!url.searchParams.get('type') || m.member_type === url.searchParams.get('type')) && (!url.searchParams.get('state') || m.review_status === url.searchParams.get('state')));
  if (p.startsWith('/admin/members/') || p === '/member/me') {
    const m = db.members.find(m => admin ? m.id === Number(p.split('/')[3]) : m.account_id === user.id);
    if (!m) fail('会员不存在', 404);
    if (method === 'GET') return structuredClone(m);
    if (p.endsWith('/reviews')) {
      if (body.result === 'REJECTED' && !body.reason?.trim()) fail('请填写驳回原因');
      m.review_status = body.result;
      m.rejection_reason = body.reason;
      m.reviewed_at = new Date().toISOString();
      m.reviews.push({
        id: Date.now(),
        result: body.result,
        reason: body.reason,
        reviewer_name: user.username,
        created_at: m.reviewed_at
      });
    } else if (p.endsWith('/account-status')) m.account.status = body.status;else if (p.endsWith('/status')) m.status = body.status;else if (p.endsWith('/credentials')) {
      m.credential = {
        site_id: 'DEMO_' + m.id,
        api_key: 'demo-key-not-valid',
        status: method === 'DELETE' ? 'DISABLED' : 'ACTIVE'
      };
    } else {
      Object.entries(body).forEach(([k, v]) => m[k.replace(/[A-Z]/g, c => '_' + c.toLowerCase())] = v);
      m.review_status = 'PENDING';
    }
    save();
    return {};
  }
  if (p.startsWith('/console/')) {
    const kind = p.split('/')[2];
    if (!db[kind]) fail('接口不存在', 404);
    if (['logs', 'interests'].includes(kind) && !admin) fail('无权限', 403);
    const scoped = db[kind].filter(r => admin || (user.role === 'ADVERTISER' ? r.advertiserId === user.id : r.publisherId === user.id));
    if (method === 'GET') return structuredClone(scoped);
    if (['logs', 'reports', 'settlements'].includes(kind)) fail('记录只读');
    const m = db.members.find(m => m.account_id === user.id);
    if (!admin && (!m || m.review_status !== 'APPROVED' || m.status !== 'ACTIVE')) fail('会员须审核通过并启用');
    if (kind === 'ads' && user.role === 'PUBLISHER') fail('无权限', 403);
    if (kind === 'slots' && user.role === 'ADVERTISER') fail('无权限', 403);
    let row = scoped.find(r => r.id === body.id);
    if (body.id && !row) fail('记录不存在', 404);
    if (method === 'DELETE') {
      db[kind] = db[kind].filter(r => r.id !== body.id);
    } else {
      const next = {
        ...body
      };
      if (kind === 'ads') {
        if (!(Number(next.totalBudget) > 0 && Number(next.unitPrice) > 0)) fail('预算与单价须大于零');
        if (!next.targetUrl?.startsWith('http://localhost:3001/products/')) fail('链接须为已登记商店商品地址');
        if (next.startTime > next.endTime) fail('结束日期不能早于开始日期');
        if (!admin && next.auditStatus === 'APPROVED' && row?.auditStatus !== 'APPROVED') fail('仅管理员可审核广告', 403);
        if (next.deliveryStatus === 'ACTIVE' && next.auditStatus !== 'APPROVED') fail('广告须审核通过');
        if (row && ['title', 'description', 'imageUrl', 'targetUrl'].some(k => row[k] !== next[k])) {
          next.auditStatus = 'PENDING';
          next.deliveryStatus = 'INACTIVE';
        }
      }
      if (row) Object.assign(row, next);else db[kind].push({
        ...next,
        id: Date.now(),
        advertiserId: user.id,
        publisherId: user.id
      });
    }
    save();
    return {};
  }
  fail('尚未提供此演示接口', 404);
}
