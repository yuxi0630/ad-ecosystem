import { request } from './request.js';

export async function getData(path) {
  const data = await request('/' + path);
  return path === 'submissions' ? data.filter(ad => !['WITHDRAWN', 'DELETED'].includes(ad.auditStatus)) : data;
}

export async function connectAdPlatform(productId) {
  const { authorizationUrl } = await request('/merchant/ad-platform', {
    method: 'POST',
    body: productId === undefined ? undefined : { productId },
  });
  window.location.assign(authorizationUrl);
}

export function mutate(path, body, method = 'POST') {
  if (path === 'submissions' && body.id) {
    return request('/submissions/' + encodeURIComponent(body.id) + '/withdraw', { method: 'POST' });
  }
  if (path === 'merchant/products') {
    const resource = body.id ? '/products/' + encodeURIComponent(body.id) : '/products';
    if (method === 'DELETE') return request(resource, { method });
    return request(resource, { method: body.id ? 'PUT' : 'POST', body });
  }
  return request('/' + path, { method, body });
}
