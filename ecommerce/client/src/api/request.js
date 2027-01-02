
import { createCsrfRequest } from '../../../../shared/http/createCsrfRequest.js';

export const request = createCsrfRequest(async function send(path, options = {}, csrf) {
  const method = options.method || 'GET';
  const productModule = /^\/(products|merchant\/products|categories|tags|session|login|logout|register|profile)(\/|\?|$)/.test(path);

  let response;
  try {
    response = await fetch((import.meta.env.VITE_API_BASE_URL || '/api') + path, {
      method,
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json',
        ...(!['GET', 'HEAD'].includes(method) && csrf ? { [csrf.headerName]: csrf.token } : {}),
      },
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch {
    throw new Error('无法连接服务器，请检查后端服务');
  }
  const payload = response.status === 204 ? null : await response.json().catch(() => null);
  if (!response.ok) {
    const message = payload?.message || (productModule ? '请求失败' : '该业务接口暂不可用');
    throw Object.assign(new Error(message), {
      status: response.status, retryAfterSeconds: Number(response.headers.get('Retry-After')),
    });
  }
  return payload?.code === 'SUCCESS' ? payload.data : payload;
}, ['/login', '/logout', '/register', '/account/password']);
