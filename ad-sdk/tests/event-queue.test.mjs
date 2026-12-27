import test from 'node:test';
import assert from 'node:assert/strict';
import { createEventQueue } from '../event-queue.js';

function environment(saved = new Map()) {
  let time = Date.parse('2026-12-01T00:00:00Z');
  let timerId = 0;
  const timers = new Map(), listeners = new Map();
  return {
    Date: { now: () => time }, navigator: { onLine: true },
    sessionStorage: {
      getItem: key => saved.get(key), setItem: (key,value) => saved.set(key,value), removeItem: key => saved.delete(key),
    },
    setTimeout: callback => { timers.set(++timerId,callback); return timerId; },
    clearTimeout: id => timers.delete(id),
    addEventListener: (name,callback) => listeners.set(name,callback),
    advance: ms => { time += ms; }, saved, timers, listeners,
  };
}
const event = () => ({ eventId: 'event-1', deliveryId: 'delivery-1', timestamp: '2026-12-01T00:00:00.000Z' });

test('network retries preserve event ID, original timestamp and click keepalive', async () => {
  const env = environment(), calls = [];
  const queue = createEventQueue(async (path,options) => {
    calls.push({ path, ...options });
    if (calls.length === 1) throw new Error('offline');
  },env);
  await queue.enqueue('click',event());
  assert.equal(env.saved.size,1);
  env.advance(1000);
  await queue.flush(true);
  assert.equal(calls.length,2);
  assert.deepEqual(calls[0].body,calls[1].body);
  assert.equal(calls[0].keepalive,true);
  assert.equal(env.saved.size,0);
});

test('offline event survives reload and is removed only after server acceptance', async () => {
  const env = environment();
  env.navigator.onLine = false;
  await createEventQueue(async () => assert.fail('must not send offline'),env).enqueue('impression',event());
  const reloaded = environment(env.saved), calls = [];
  await createEventQueue(async (path,options) => calls.push({path,...options}),reloaded).flush();
  assert.equal(calls.length,1);
  assert.deepEqual(calls[0].body,event());
  assert.equal(reloaded.saved.size,0);
});

test('permanent rejection is not retried and an expired CSRF token gets one retry', async () => {
  for (const status of [400,401,404,409]) {
    const env = environment();
    await createEventQueue(async () => { throw {status}; },env).enqueue('click',event());
    assert.equal(env.saved.size,0);
  }
  const env = environment();
  let calls = 0;
  const queue = createEventQueue(async () => { calls++; throw {status:403}; },env);
  await queue.enqueue('click',event());
  assert.equal(env.saved.size,1);
  env.advance(1000);
  await queue.flush();
  assert.equal(calls,2);
  assert.equal(env.saved.size,0);
});

test('expired events are discarded and storage denial still allows in-memory retry', async () => {
  const env = environment();
  env.navigator.onLine = false;
  await createEventQueue(async () => {},env).enqueue('click',event());
  env.advance(24*60*60*1000);
  env.navigator.onLine = true;
  await createEventQueue(async () => assert.fail('expired event must not be sent'),env).flush();
  assert.equal(env.saved.size,0);

  let calls = 0;
  const blocked = environment();
  Object.defineProperty(blocked,'sessionStorage',{get() { throw new Error('disabled'); }});
  const queue = createEventQueue(async () => { if (++calls === 1) throw new Error('offline'); },blocked);
  await queue.enqueue('click',event());
  blocked.advance(1000);
  await queue.flush();
  assert.equal(calls,2);
});

test('events enqueued during an in-flight batch remain queued for the next batch', async () => {
  const env = environment();
  let release;
  const calls = [];
  const queue = createEventQueue(async (path,{body}) => {
    calls.push(body.eventId);
    if (calls.length === 1) await new Promise(resolve => { release=resolve; });
  },env);
  const first = queue.enqueue('impression',event());
  queue.enqueue('click',{...event(),eventId:'event-2'});
  release();
  await first;
  assert.equal(env.saved.size,1);
  await queue.flush();
  assert.deepEqual(calls,['event-1','event-2']);
  assert.equal(env.saved.size,0);
});
