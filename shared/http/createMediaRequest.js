
// Each site owns its CSRF cache, even when clients share the same implementation.
export function createMediaRequest(baseUrl) {
  let csrf;

  return async function request(path, options = {}) {
    const method = options.method || 'GET';
    const writes = !['GET', 'HEAD'].includes(method);
    if (writes && !csrf) csrf = await request('/auth/csrf');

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
    if ([401, 403].includes(response.status) || ['/auth/login', '/auth/logout', '/auth/register'].includes(path)) csrf = null;
    if (!response.ok) throw Object.assign(new Error(payload?.message || '请求失败'), { status: response.status });
    const value = payload?.code === 'SUCCESS' ? payload.data : payload;
    if (path === '/auth/csrf') csrf = value;
    return value;
  };
}
