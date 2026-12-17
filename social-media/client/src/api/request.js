import { mockRequest } from '../mock/handler.js';
export const mockMode = import.meta.env.VITE_USE_MOCK !== 'false';
export async function request(path, options = {}) {
  if (mockMode) return mockRequest(path, options);
  const response = await fetch((import.meta.env.VITE_API_BASE_URL || '/api') + path, {
    credentials: 'include',
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...options.headers
    },
    body: options.body === undefined ? undefined : JSON.stringify(options.body)
  });
  if (!response.ok) throw new Error('请求失败（' + response.status + '），请检查真实接口是否已实现');
  return response.status === 204 ? null : response.json();
}
