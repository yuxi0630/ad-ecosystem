const localStorage = globalThis.localStorage || {
  getItem: () => null,
  setItem: () => {}
};
const sessionStorage = globalThis.sessionStorage || {
  getItem: () => null,
  setItem: () => {},
  removeItem: () => {}
};
import { products, categories as productCategories, tags, refreshSeedImage } from './catalog.js';
const key = 'ecommerce-demo-v1';
let db = JSON.parse(localStorage.getItem(key) || 'null') || {
  products,
  categories: productCategories,
  tags,
  submissions: [],
  accounts: []
};
// Refresh only original placeholder images; keep merchant edits and custom assets.
db.products.forEach(refreshSeedImage);
const save = () => localStorage.setItem(key, JSON.stringify(db));
const fail = (m, status = 400) => {
  throw Object.assign(new Error(m), {
    status
  });
};
export async function mockRequest(path, {
  method = 'GET',
  body = {}
} = {}) {
  let user = JSON.parse(sessionStorage.getItem('ecommerce-user') || 'null');
  if (path === '/session') return user;
  if (path === '/login') {
    const a = db.accounts.find(a => a.username === body.username);
    if (!['consumer', 'merchant'].includes(body.username) && !a) fail('演示账号 consumer / merchant，密码 demo123');
    if (body.password !== 'demo123') fail('演示密码为 demo123');
    user = a || {
      id: body.username === 'merchant' ? 2 : 1,
      username: body.username,
      role: body.username === 'merchant' ? 'MERCHANT' : 'CONSUMER',
      nickname: body.username
    };
    sessionStorage.setItem('ecommerce-user', JSON.stringify(user));
    return user;
  }
  if (path === '/logout') {
    sessionStorage.removeItem('ecommerce-user');
    return null;
  }
  if (path === '/register') {
    if (db.accounts.some(a => a.username === body.username) || ['consumer', 'merchant'].includes(body.username)) fail('用户名已存在');
    if (!['MERCHANT', 'CONSUMER'].includes(body.role)) fail('角色错误');
    db.accounts.push({
      id: Date.now(),
      username: body.username,
      role: body.role,
      nickname: body.username
    });
    save();
    return {};
  }
  if (path === '/profile') {
    if (!user) fail('请登录', 401);
    user = {
      ...user,
      nickname: body.nickname
    };
    sessionStorage.setItem('ecommerce-user', JSON.stringify(user));
    return user;
  }
  if (method === 'GET' && ['/products', '/categories', '/tags', '/submissions'].includes(path)) return structuredClone(db[path.slice(1)]);
  if (!user || user.role !== 'MERCHANT') fail('仅商家可操作', 403);
  if (path === '/products') {
    const row = db.products.find(p => p.id === body.id);
    if (row && row.merchantId !== user.id) fail('无权操作其他商家商品', 403);
    if (method === 'DELETE') {
      db.products = db.products.filter(p => p.id !== body.id);
    } else {
      if (!body.name?.trim() || !(Number(body.price) >= 0)) fail('商品名称必填，价格不得为负');
      if (row) Object.assign(row, body);else db.products.push({
        ...body,
        id: Date.now(),
        merchantId: user.id,
        merchant: user.nickname
      });
    }
    save();
    return {};
  }
  if (['/categories', '/tags'].includes(path)) {
    const name = body.name?.trim();
    if (!name || db[path.slice(1)].includes(name)) fail('名称为空或重复');
    db[path.slice(1)].push(name);
    save();
    return {};
  }
  if (path === '/submissions') {
    const p = db.products.find(p => p.id === Number(body.productId));
    if (!p || p.merchantId !== user.id || p.status !== 'ON_SHELF') fail('请选择自己的已上架商品');
    if (!(Number(body.totalBudget) > 0 && Number(body.unitPrice) > 0)) fail('预算、单价必须大于零');
    db.submissions.push({
      ...body,
      id: Date.now(),
      merchantId: user.id,
      category: p.category,
      tags: p.tags,
      targetUrl: '/products/' + p.id,
      platformAdId: 'DEMO_' + Date.now(),
      auditStatus: 'PENDING',
      reason: '演示提交；未连接广告平台'
    });
    save();
    return {};
  }
  fail('接口不存在', 404);
}
