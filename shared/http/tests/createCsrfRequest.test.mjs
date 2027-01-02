import assert from 'node:assert/strict';
import { test } from 'node:test';
import { createCsrfRequest } from '../createCsrfRequest.js';

const token = value => ({ headerName: 'X-CSRF', token: value });

test('prefetches and concurrent writes share one acquisition and reuse its token', async () => {
  const calls = [];
  let release;
  const response = new Promise(resolve => { release = resolve; });
  const request = createCsrfRequest(async (path, options, csrf) => {
    calls.push({ path, options, csrf });
    return path === '/auth/csrf' ? response : null;
  });
  const requests = [request('/auth/csrf'), request('/auth/csrf'),
    request('/events/click', { method: 'POST' }), request('/comments', { method: 'POST' })];
  await Promise.resolve();
  assert.equal(calls.length, 1);
  release(token('first'));
  await Promise.all(requests);
  await request('/auth/csrf');
  await request('/comments', { method: 'POST' });
  assert.equal(calls.filter(call => call.path === '/auth/csrf').length, 1);
  assert.ok(calls.filter(call => call.path !== '/auth/csrf').every(call => call.csrf.token === 'first'));
});

test('failed acquisition is retried on the next request, not in a loop', async () => {
  let attempts = 0;
  const request = createCsrfRequest(async () => {
    if (++attempts === 1) throw new Error('offline');
    return token('recovered');
  });
  await assert.rejects(request('/auth/csrf'), /offline/);
  assert.equal(attempts, 1);
  assert.deepEqual(await request('/auth/csrf'), token('recovered'));
});

test('authentication changes invalidate tokens and access failures do not replay writes', async () => {
  let acquisitions = 0, denied = 0;
  const used = [];
  const request = createCsrfRequest(async (path, options, csrf) => {
    if (path === '/auth/csrf') return token(String(++acquisitions));
    used.push(csrf?.token);
    if (path === '/denied') {
      denied++;
      throw Object.assign(new Error('forbidden'), { status: 403 });
    }
    return null;
  }, ['/login']);
  await request('/login', { method: 'POST' });
  await request('/comments', { method: 'POST' });
  await assert.rejects(request('/denied', { method: 'POST' }), { status: 403 });
  assert.equal(denied, 1);
  await request('/comments', { method: 'POST' });
  assert.deepEqual(used, ['1', '2', '2', '3']);
});

test('an old in-flight token cannot repopulate the cache after session invalidation', async () => {
  let release, acquisitions = 0;
  const delayed = new Promise(resolve => { release = resolve; });
  const request = createCsrfRequest(async path => {
    if (path === '/auth/csrf') return ++acquisitions === 1 ? delayed : token('new');
    throw Object.assign(new Error('expired'), { status: 401 });
  });
  const old = request('/auth/csrf');
  await Promise.resolve();
  await assert.rejects(request('/session'), { status: 401 });
  release(token('old'));
  assert.deepEqual(await old, token('new'));
  assert.deepEqual(await request('/auth/csrf'), token('new'));
  assert.equal(acquisitions, 2);
});

test('ordinary reads do not acquire a token and malformed responses are not cached', async () => {
  let acquisitions = 0;
  const request = createCsrfRequest(async path => {
    if (path !== '/auth/csrf') return [];
    return ++acquisitions === 1 ? null : token('valid');
  });
  await request('/articles');
  assert.equal(acquisitions, 0);
  await assert.rejects(request('/auth/csrf'), /CSRF/);
  assert.deepEqual(await request('/auth/csrf'), token('valid'));
});
