import { articles, categories, demoAd } from './content.js';
import { mockAuth } from './auth.js';

export async function mockRequest(path, { method = 'GET', body = {} } = {}) {
  if (path.startsWith('/auth/')) return mockAuth(path, method, body);
  if (path === '/articles') return structuredClone(articles);
  if (path === '/content-categories') return categories;
  if (path === '/ad') return demoAd;
  throw Object.assign(new Error('接口不存在'), { status: 404 });
}
