
import { createCsrfRequest } from './createCsrfRequest.js';

// Each site owns its CSRF cache, even when clients share the same implementation.
export function createMediaRequest(baseUrl) {
  return createCsrfRequest(async function send(path, options = {}, csrf) {
    const method = options.method || 'GET';
    const writes = !['GET', 'HEAD'].includes(method);

    let response;
    try {
      response = await fetch(baseUrl + path, {
        method,
        credentials: 'same-origin',
        keepalive: options.keepalive,
        headers: {
          'Content-Type': 'application/json',
          ...(writes && csrf ? { [csrf.headerName]: csrf.token } : {}),
        },
        body: options.body === undefined ? undefined : JSON.stringify(options.body),
      });
    } catch {
      throw new Error('无法连接服务器');
    }
    const payload = response.status === 204 ? null : await response.json().catch(() => null);
    if (!response.ok) throw Object.assign(new Error(payload?.message || '请求失败'), {
      status: response.status, retryAfterSeconds: Number(response.headers.get('Retry-After')),
    });
    const value = payload?.code === 'SUCCESS' ? payload.data : payload;
    return value;
  }, ['/auth/login', '/auth/logout', '/auth/register', '/account/password']);
}
