import test from 'node:test';
import assert from 'node:assert/strict';
import { authDestination, loginDestination } from '../src/authDestination.js';

test('returns to the create-ad page after login, preserving query and hash', () => {
  assert.equal(authDestination('/advertiser/products?productId=12#editor'), '/advertiser/products?productId=12#editor');
  assert.equal(authDestination(undefined), '/');
});

test('switching roles returns to the new account workspace', () => {
  for (const [role, home] of [['ADMIN', '/admin'], ['ADVERTISER', '/advertiser'], ['PUBLISHER', '/publisher']]) {
    for (const previous of ['/admin/members', '/advertiser/products?productId=12#editor', '/publisher/slots']) {
      if (!previous.startsWith(home + '/')) assert.equal(loginDestination(previous, role), home);
    }
    assert.equal(loginDestination('/forbidden', role), home);
    assert.equal(loginDestination(undefined, role), home);
  }
  assert.equal(loginDestination('/membership', 'ADMIN'), '/admin');
});

test('re-login preserves destinations accessible to the current role', () => {
  assert.equal(loginDestination('/advertiser/products?productId=12#editor', 'ADVERTISER'), '/advertiser/products?productId=12#editor');
  assert.equal(loginDestination('/account', 'PUBLISHER'), '/account');
  assert.equal(loginDestination('/membership', 'PUBLISHER'), '/membership');
  assert.equal(loginDestination('/advertiser-other', 'PUBLISHER'), '/advertiser-other');
  assert.equal(loginDestination('//outside.example', 'ADMIN'), '/admin');
});

test('rejects external destinations and authentication loops', () => {
  for (const value of ['https://outside.example/', '//outside.example/', '/\\outside.example/', '/login', '/register?from=x']) {
    assert.equal(authDestination(value, '/advertiser'), '/advertiser');
  }
});
