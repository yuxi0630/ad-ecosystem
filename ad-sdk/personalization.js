export function createPersonalization(request) {
  const send = (path, body) => request(path, { method: 'POST', body });
  let initialization;
  let generation = 0;
  let syncAttempted = false;
  const recheckKey = 'ad-identity-sync-return';
  let browserChecked = false;
  let browserStorage;
  try {
    browserStorage = globalThis.sessionStorage;
    const returning = Number(browserStorage?.getItem(recheckKey));
    browserChecked = returning > Date.now() - 120000;
    browserStorage?.removeItem(recheckKey);
  } catch { /* Identity redirects still work when browser storage is unavailable. */ }
  function redirect(url) {
    // A one-use return marker prevents another verification bounce after the callback.
    try { browserStorage?.setItem(recheckKey, String(Date.now())); } catch { return false; }
    if (!browserStorage) return false;
    location.replace(url);
    return true;
  }
  let snapshot = { choice: 'unset', loaded: false, pending: false, synced: false };
  const listeners = new Set();
  const publish = preference => {
    if (snapshot.loaded && JSON.stringify(snapshot) === JSON.stringify({ ...preference, loaded: true })) return snapshot;
    snapshot = { ...preference, loaded: true };
    for (const listener of listeners) listener();
    return snapshot;
  };

  function initializePersonalization() {
    initialization ??= refreshPersonalization();
    return initialization;
  }

  async function refreshPersonalization() {
    if (snapshot.redirecting) return snapshot;
    const revision = ++generation;
    try {
      const preference = await request('/identity/consent');
      if (revision !== generation) return snapshot;
      const recheck = preference.choice === 'granted' && preference.synced && !preference.pending
        && !browserChecked && browserStorage && !syncAttempted;
      if (recheck) {
        browserChecked = true;
        syncAttempted = true;
        publish({ ...preference, synced: false, redirecting: true });
        const result = await send('/identity/revalidate', { returnPath: location.pathname + location.search + location.hash });
        if (revision !== generation) return snapshot;
        if (result?.syncUrl && redirect(result.syncUrl)) return snapshot;
        publish({ ...preference, synced: false, redirecting: false });
        return snapshot;
      }
      publish(preference);
      // Resume only an already accepted Cookie choice, never grant on first visit.
      if (preference.choice === 'granted' && preference.needsSync && !syncAttempted) {
        syncAttempted = true;
        const saved = await send('/identity/consent', {
          choice: 'granted', returnPath: location.pathname + location.search + location.hash,
        });
        if (revision !== generation) return snapshot;
        publish({ ...saved, redirecting: Boolean(saved.syncUrl) });
        if (saved.syncUrl) {
          try { browserStorage?.setItem(recheckKey, String(Date.now())); } catch { /* Optional marker. */ }
          location.replace(saved.syncUrl);
        }
      }
      return snapshot;
    } catch {
      if (revision === generation) publish({ choice: 'unset', pending: false, unavailable: true });
      return snapshot;
    }
  }

  return {
    initializePersonalization,
    refreshPersonalization,
    getPersonalization: () => snapshot,
    subscribePersonalization(listener) {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    async setPersonalization(choice) {
      if (!['granted', 'denied'].includes(choice)) throw new Error('广告偏好无效');
      ++generation;
      syncAttempted = true;
      const saved = await send('/identity/consent', {
        choice,
        returnPath: location.pathname + location.search + location.hash,
      });
      publish(saved);
      initialization = Promise.resolve(snapshot);
      if (saved.syncUrl) {
        try { browserStorage?.setItem(recheckKey, String(Date.now())); } catch { /* Optional marker. */ }
        location.replace(saved.syncUrl);
      }
      return snapshot;
    },
    async trackProductView(productId, eventId) {
      await initializePersonalization();
      const account = snapshot.accountAllowed && !snapshot.accountPending;
      const browser = snapshot.choice === 'granted' && !snapshot.pending && snapshot.synced && !snapshot.redirecting;
      if (!account && !browser) return;
      return send('/events/browse', { productId, eventId, timestamp: new Date().toISOString(),
        consentVersion: snapshot.version || 0, accountConsentVersion: account ? snapshot.accountVersion : 0 }).catch(() => {});
    },
  };
}
