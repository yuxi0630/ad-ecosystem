import test from 'node:test';
import assert from 'node:assert/strict';
import { createPersonalization } from '../personalization.js';

globalThis.location = { pathname: '/products/1', search: '', hash: '', replace: () => assert.fail('unexpected redirect') };

test('first visit reads preference without automatically granting or redirecting', async () => {
  const calls = [];
  const sdk = createPersonalization(async (...args) => { calls.push(args); return {choice:'unset',needsSync:false}; });
  await sdk.initializePersonalization();
  assert.deepEqual(calls,[['/identity/consent']]);
  await sdk.trackProductView(1,'event');
  assert.equal(calls.length,1);
});

test('explicit cookie consent permits synced browsing and carries its version', async () => {
  const calls = [];
  const sdk = createPersonalization(async (path,options) => {
    calls.push({path,options});
    return options ? {choice:options.body.choice || 'granted',version:2,pending:false,synced:true}
      : {choice:'unset'};
  });
  await sdk.setPersonalization('granted');
  await sdk.trackProductView(1,'browse-1');
  assert.equal(calls[0].options.body.choice,'granted');
  assert.equal(calls[1].path,'/events/browse');
  assert.equal(calls[1].options.body.consentVersion,2);
  await sdk.setPersonalization('denied');
  await sdk.trackProductView(1,'browse-2');
  assert.equal(calls.filter(call=>call.path==='/events/browse').length,1);
});

test('an old preference read cannot overwrite a completed withdrawal', async () => {
  let completeRead;
  const sdk = createPersonalization((path,options) => options
    ? Promise.resolve({choice:'denied',version:3,pending:true})
    : new Promise(resolve => { completeRead=resolve; }));
  const loading = sdk.initializePersonalization();
  await sdk.setPersonalization('denied');
  completeRead({choice:'granted',version:2});
  await loading;
  assert.equal(sdk.getPersonalization().choice,'denied');
  assert.equal(sdk.getPersonalization().pending,true);
});

test('unacknowledged grant does not collect browsing', async () => {
  const sdk = createPersonalization(async (path) => {
    assert.equal(path,'/identity/consent');
    return {choice:'granted',version:1,pending:true};
  });
  await sdk.trackProductView(1,'browse');
});

test('registered account authorization works when optional cookies are refused', async () => {
  const calls=[];
  const sdk=createPersonalization(async (path,options)=>{
    calls.push({path,options});
    return {choice:'denied',version:2,accountAllowed:true,accountVersion:1,accountPending:false};
  });
  await sdk.trackProductView(1,'account-browse');
  assert.equal(calls.length,2);
  assert.equal(calls[1].path,'/events/browse');
  assert.equal(calls[1].options.body.accountConsentVersion,1);
});

test('a synced browser revalidates once and consumes its callback marker without a redirect loop', async () => {
  const values = new Map();
  globalThis.sessionStorage = { getItem: key => values.get(key), setItem: (key, value) => values.set(key, value), removeItem: key => values.delete(key) };
  const originalReplace = location.replace;
  const redirects = [];
  location.replace = url => redirects.push(url);
  const calls = [];
  const request = async (path, options) => {
    calls.push({ path, options });
    return path === '/identity/revalidate' ? { syncUrl: '/sync?ticket=one' }
      : { choice: 'granted', synced: true, pending: false, version: 1 };
  };
  try {
    const first = createPersonalization(request);
    await first.initializePersonalization();
    await first.refreshPersonalization();
    await first.trackProductView(1, 'waiting');
    assert.deepEqual(redirects, ['/sync?ticket=one']);
    assert.equal(calls.filter(call => call.path === '/identity/revalidate').length, 1);
    assert.equal(calls.filter(call => call.path === '/events/browse').length, 0);
    const returning = createPersonalization(request);
    await returning.initializePersonalization();
    await returning.trackProductView(1, 'returned');
    assert.equal(calls.filter(call => call.path === '/identity/revalidate').length, 1);
    assert.equal(calls.filter(call => call.path === '/events/browse').length, 1);
    assert.equal(values.size, 0);
  } finally {
    delete globalThis.sessionStorage;
    location.replace = originalReplace;
  }
});
