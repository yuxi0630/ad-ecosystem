import { request } from './request.js';

export const getData = path => request('/' + path);

export function mutate(path, body, method = 'POST') {
  if (path === 'merchant/products') {
    const resource = body.id ? '/products/' + encodeURIComponent(body.id) : '/products';
    if (method === 'DELETE') return request(resource, { method });
    return request(resource, { method: body.id ? 'PUT' : 'POST', body });
  }
  return request('/' + path, { method, body });
}
