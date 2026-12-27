import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { transformSync } from 'rolldown/utils';

const { init } = await import(new URL('../../../ad-sdk/index.js', import.meta.url));
const siteCode = '00000000-0000-0000-0000-000000000001';
const config = { siteCode, positions: [{ positionCode: 'banner' }] };
const valid = { adId: 1, deliveryId: 'delivery', title: '商品广告', imageUrl: '/image.jpg', targetUrl: 'https://shop.example/item', slotCode: 'banner', slotSize: '1200×240' };
const calls = [];
const sdk = init({ request: async path => {
  calls.push(path);
  if (path === '/identity/consent') return { choice: 'denied' };
  if (path === '/ad-config') return config;
  return valid;
} });
assert.deepEqual(await sdk.requestAd('banner', '科技'), valid);
const query = new URL(calls.at(-1), 'https://media.example').searchParams;
assert.equal(query.get('siteCode'), siteCode);
assert.equal(query.get('positionCode'), 'banner');
assert.equal(query.get('contextCategory'), '科技');
assert.equal(query.has('slot'), false);
assert.equal(await sdk.requestAd('unknown'), null);
for (const outcome of [null, 'failure']) {
  const client = init({ request: async path => {
    if (path === '/identity/consent') return {};
    if (path === '/ad-config') return config;
    if (outcome === 'failure') throw new Error('offline');
    return outcome;
  } });
  assert.equal(await client.requestAd('banner'), null);
}
let attempts = 0;
const retry = init({ request: async path => {
  if (path === '/identity/consent') return {};
  if (path === '/ad-config') {
    if (++attempts === 1) throw new Error('offline');
    return config;
  }
  return valid;
} });
assert.equal(await retry.requestAd('banner'), null);
assert.deepEqual(await retry.requestAd('banner'), valid);

const multiConfig = { siteCode, positions: ['banner', 'feed', 'sidebar', 'article-comments'].map(positionCode => ({ positionCode })) };
function createClient(inventory, ignoreExclusions = false) {
  const queries = [];
  return { queries, client: init({ request: async path => {
    if (path === '/identity/consent') return {};
    if (path === '/ad-config') return multiConfig;
    const query = new URL(path, 'https://media.example').searchParams;
    queries.push(query);
    const excluded = query.getAll('excludeAdIds').map(Number);
    await new Promise(resolve => setTimeout(resolve, 2));
    const adId = inventory.find(id => ignoreExclusions || !excluded.includes(id));
    return adId ? { ...valid, adId, slotCode: query.get('positionCode') } : null;
  } }) };
}
const multi = createClient([1, 2, 3]);
const ads = await Promise.all(['banner', 'feed', 'sidebar'].map(code => multi.client.requestAd(code)));
assert.deepEqual(ads.map(ad => ad.adId), [1, 2, 3]);
assert.deepEqual(multi.queries[2].getAll('excludeAdIds'), ['1', '2']);
const single = createClient([1]);
const oneAd = await Promise.all(['banner', 'feed', 'sidebar'].map(code => single.client.requestAd(code)));
assert.equal(oneAd.filter(Boolean).length, 1);
const stale = createClient([1], true);
assert.ok(await stale.client.requestAd('banner'));
assert.equal(await stale.client.requestAd('feed'), null);
const lifecycle = createClient([1]);
const placement = { active: true };
assert.ok(await lifecycle.client.requestAd('banner', '', placement));
placement.active = false;
lifecycle.client.releaseAd(placement);
assert.ok(await lifecycle.client.requestAd('article-comments'));
const cancelled = createClient([1]);
const lease = { active: true };
const abandoned = cancelled.client.requestAd('banner', '', lease);
lease.active = false;
cancelled.client.releaseAd(lease);
assert.equal(await abandoned, null);
assert.ok(await cancelled.client.requestAd('feed'));
const independent = createClient([1]);
assert.ok(await independent.client.requestAd('banner'));

const newsFeed = await readFile(new URL('../../../news-media/client/src/features/content/Feed.jsx', import.meta.url), 'utf8');
const detailView = newsFeed.slice(newsFeed.indexOf('function ArticleView'), newsFeed.indexOf('function NewsRow'));
assert.doesNotMatch(detailView, /slot="(?:banner|feed)"/);
assert.match(detailView, /<AdCard slot="article-comments"[^>]+\/>\s*<Comments/);

// Render the real component against delivery outcomes; replace only the network hook.
const componentSource = await readFile(new URL('../../../shared/ui/MediaAdCard.jsx', import.meta.url), 'utf8');
const prepared = componentSource
  .replace("import { useEffect, useRef, useState } from 'react';", "import React, { useEffect, useRef, useState } from '" + import.meta.resolve('react') + "';")
  .replace("import { useAd } from './useAd.js';", 'function useAd() { return { data: globalThis.__testAd, ref: null }; }')
  .replace("import './media-ad-card.css';", '');
const transformed = transformSync('MediaAdCard.jsx', prepared, { jsx: { runtime: 'classic' } });
assert.equal(transformed.errors.length, 0);
const { default: Card } = await import('data:text/javascript;base64,' + Buffer.from(transformed.code).toString('base64'));
const originalWindow = globalThis.window;
try {
  globalThis.window = { location: { origin: 'https://media.example' } };
  const render = data => {
    globalThis.__testAd = data;
    return renderToStaticMarkup(createElement(Card, { slot: 'banner' }));
  };
  for (const data of [null, undefined, {}, { ...valid, deliveryId: null }, { ...valid, imageUrl: '' },
    { ...valid, title: 3 }, { ...valid, targetUrl: 'javascript:alert(1)' },
    { ...valid, slotCode: 'feed' }, { ...valid, slotSize: '0×240' }, { ...valid, slotSize: {} }]) {
    assert.equal(render(data), '');
  }
  const html = render(valid);
  assert.match(html, /media-ad-placement/);
  assert.match(html, /<img/);
  assert.doesNotMatch(html, /暂无广告|placeholder/);
  console.log('Passed SDK routing, concurrent deduplication, inventory exhaustion, cancellation/release, article positions, and 11 rendering checks.');
} finally {
  globalThis.window = originalWindow;
  delete globalThis.__testAd;
}
