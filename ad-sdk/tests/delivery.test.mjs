import test from 'node:test';
import assert from 'node:assert/strict';
import { createDelivery } from '../delivery.js';

test('requests the platform slot ID registered for the local page mount', async () => {
  let query;
  const delivery = createDelivery({ initializePersonalization: async () => ({}), request: async path => {
    if (path === '/ad-config') return { siteCode: 'site', positions: [{ positionCode: 'home-hero', mountPoint: 'banner', adSlotId: 23 }] };
    query = new URLSearchParams(path.split('?')[1]);
    return { adId: 7, slotCode: 'home-hero' };
  } });
  const ad = await delivery.requestAd('banner');
  assert.equal(query.get('adSlotId'), '23');
  assert.equal(query.get('positionCode'), 'home-hero');
  assert.equal(ad.slotCode, 'banner');
});

test('unbound positions never request inventory', async () => {
  const calls = [];
  const delivery = createDelivery({ initializePersonalization: async () => ({}), request: async path => {
    calls.push(path);
    return { siteCode: 'site', positions: [{ positionCode: 'feed' }] };
  } });
  assert.equal(await delivery.requestAd('feed'), null);
  assert.deepEqual(calls, ['/ad-config']);
});
