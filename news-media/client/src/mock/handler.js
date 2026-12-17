import { articles, categories, demoAd } from './content.js';

export async function mockRequest(path) {
  if (path === '/articles') return structuredClone(articles);
  if (path === '/content-categories') return categories;
  if (path === '/ad') return demoAd;
  throw Object.assign(new Error('接口不存在'), { status: 404 });
}
