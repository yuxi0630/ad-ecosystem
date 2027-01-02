import assert from 'node:assert/strict';
import { test } from 'node:test';
import { createMediaRequest } from '../createMediaRequest.js';

test('media clients isolate CSRF state and refresh it after access failure', async () => {
  const calls = [];
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (url, options) => {
    calls.push({ url, ...options });
    if (url.endsWith('/auth/csrf')) {
      return Response.json({ code: 'SUCCESS', data: { headerName: 'X-CSRF', token: url } });
    }
    if (url.endsWith('/denied')) return Response.json({ message: '无权访问' }, { status: 403 });
    return new Response(null, { status: 204 });
  };
  try {
    const news = createMediaRequest('/news/api');
    const social = createMediaRequest('/social/api');
    assert.equal(await news('/comments', { method: 'POST', body: { text: 'hello' }, keepalive: true }), null);
    await social('/likes', { method: 'POST' });
    assert.equal(calls[1].headers['X-CSRF'], '/news/api/auth/csrf');
    assert.equal(calls[3].headers['X-CSRF'], '/social/api/auth/csrf');
    assert.equal(calls[1].body, JSON.stringify({ text: 'hello' }));
    assert.equal(calls[1].keepalive, true);
    assert.equal(calls[1].credentials, 'same-origin');
    await assert.rejects(news('/denied'), { message: '无权访问', status: 403 });
    await news('/comments', { method: 'POST' });
    assert.equal(calls.filter(call => call.url === '/news/api/auth/csrf').length, 2);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('media requests preserve network errors and handle non-JSON failures', async () => {
  const originalFetch = globalThis.fetch;
  const request = createMediaRequest('/api');
  try {
    globalThis.fetch = async () => { throw new Error('offline'); };
    await assert.rejects(request('/articles'), { message: '无法连接服务器' });
    globalThis.fetch = async () => new Response('unavailable', { status: 503 });
    await assert.rejects(request('/articles'), { message: '请求失败', status: 503 });
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test('login lockout preserves the server retry interval for the countdown', async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async url => url.endsWith('/auth/csrf')
    ? Response.json({ code: 'SUCCESS', data: { headerName: 'X-CSRF', token: 'token' } })
    : Response.json({ message: '登录已锁定' }, { status: 429, headers: { 'Retry-After': '600' } });
  try {
    await assert.rejects(createMediaRequest('/api')('/auth/login', { method: 'POST' }), {
      status: 429, retryAfterSeconds: 600,
    });
  } finally {
    globalThis.fetch = originalFetch;
  }
});
