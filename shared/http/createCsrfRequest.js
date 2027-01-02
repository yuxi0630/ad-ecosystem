// Keep both the token and an in-flight acquisition private to each site client.
export function createCsrfRequest(send, invalidatingPaths = []) {
  let token;
  let pending;
  let generation = 0;

  function clear() {
    generation++;
    token = undefined;
    pending = undefined;
  }

  function acquire() {
    if (token) return Promise.resolve(token);
    if (pending) return pending;
    const revision = generation;
    const operation = Promise.resolve().then(() => send('/auth/csrf', { method: 'GET' })).then(value => {
      // An authentication change must not restore a token from the old session.
      if (revision !== generation) return acquire();
      if (!value?.headerName || !value?.token) throw new Error('服务器 CSRF 响应异常');
      token = value;
      return value;
    }).finally(() => {
      if (pending === operation) pending = undefined;
    });
    pending = operation;
    return operation;
  }

  return async function request(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    if (path === '/auth/csrf' && method === 'GET') return acquire();
    const csrf = !['GET', 'HEAD'].includes(method) ? await acquire() : undefined;
    try {
      const value = await send(path, { ...options, method }, csrf);
      if (invalidatingPaths.includes(path)) clear();
      return value;
    } catch (error) {
      // Preserve existing recovery behavior without automatically replaying writes.
      if ([401, 403].includes(error?.status)) clear();
      throw error;
    }
  };
}
