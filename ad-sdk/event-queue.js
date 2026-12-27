const KEY = 'ad-sdk:events:v1';
const TTL = 23 * 60 * 60 * 1000;
const LIMIT = 100;

// This tab's queue survives reloads. Once the media server accepts an event,
// its durable outbox owns delivery to the platform.
export function createEventQueue(request, environment = globalThis) {
  const now = () => environment.Date.now();
  let pending = [];
  let running;
  let timer;
  let storage;
  try {
    storage = environment.sessionStorage;
    const saved = JSON.parse(storage?.getItem(KEY) || '[]');
    if (Array.isArray(saved)) pending = saved.filter(valid).slice(-LIMIT);
  } catch { /* Storage may be disabled; the in-memory queue still works. */ }

  function valid(item) {
    return ['impression', 'click'].includes(item?.kind)
      && typeof item.body?.eventId === 'string' && typeof item.body?.deliveryId === 'string'
      && Number.isFinite(Date.parse(item.body?.timestamp))
      && Number.isFinite(item.createdAt) && item.createdAt <= now() && now() - item.createdAt < TTL;
  }

  function persist() {
    try {
      if (pending.length) storage?.setItem(KEY, JSON.stringify(pending));
      else storage?.removeItem(KEY);
    } catch { /* Keep the in-memory copy if storage is full or unavailable. */ }
  }

  function schedule() {
    environment.clearTimeout(timer);
    pending = pending.filter(valid);
    persist();
    if (!pending.length || environment.navigator?.onLine === false) return;
    const delay = Math.max(0, Math.min(...pending.map(item => item.nextAttempt || 0)) - now());
    timer = environment.setTimeout(() => { void flush(); }, delay);
  }

  function flush(keepalive = false) {
    if (running) return running;
    running = (async () => {
      if (environment.navigator?.onLine === false) return;
      pending = pending.filter(valid);
      // Bound each batch, including requests made while leaving a page.
      for (const item of [...pending].filter(value => !value.nextAttempt || value.nextAttempt <= now()).slice(0, 10)) {
        try {
          await request('/events/' + item.kind, { method: 'POST', body: item.body, keepalive });
          pending = pending.filter(value => value.body.eventId !== item.body.eventId);
        } catch (error) {
          const status = error?.status;
          const retry = !status || [408, 425, 429].includes(status) || status >= 500
            || (status === 403 && !item.csrfRetried);
          if (!retry) pending = pending.filter(value => value.body.eventId !== item.body.eventId);
          else {
            if (status === 403) item.csrfRetried = true;
            item.attempts = (item.attempts || 0) + 1;
            item.nextAttempt = now() + Math.min(60000, 1000 * 2 ** Math.min(item.attempts - 1, 6));
          }
        }
        persist();
      }
    })().finally(() => {
      running = null;
      schedule();
    });
    return running;
  }

  const resume = () => {
    for (const item of pending) item.nextAttempt = 0;
    void flush();
  };
  environment.addEventListener?.('online', resume);
  environment.addEventListener?.('pagehide', () => { void flush(true); });
  environment.document?.addEventListener('visibilitychange', () => {
    if (environment.document.visibilityState === 'hidden') void flush(true);
    else resume();
  });
  schedule();

  return {
    enqueue(kind, body) {
      if (!['impression', 'click'].includes(kind)) throw new Error('Invalid ad event');
      if (!pending.some(item => item.body.eventId === body.eventId)) {
        pending.push({ kind, body, createdAt: now(), attempts: 0, nextAttempt: 0 });
        pending = pending.slice(-LIMIT);
        persist();
      }
      return flush(kind === 'click');
    },
    flush,
  };
}
