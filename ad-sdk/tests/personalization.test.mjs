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
