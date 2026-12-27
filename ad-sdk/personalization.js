export function createPersonalization(request) {
  const send = (path, body) => request(path, { method: 'POST', body });
  let initialization;
  let generation = 0;
  let syncAttempted = false;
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
    const revision = ++generation;
    try {
      const preference = await request('/identity/consent');
      if (revision !== generation) return snapshot;
      publish(preference);
      // Resume only an already accepted Cookie choice, never grant on first visit.
      if (preference.choice === 'granted' && preference.needsSync && !syncAttempted) {
        syncAttempted = true;
        const saved = await send('/identity/consent', {
          choice: 'granted', returnPath: location.pathname + location.search + location.hash,
        });
        if (revision !== generation) return snapshot;
        publish({ ...saved, redirecting: Boolean(saved.syncUrl) });
        if (saved.syncUrl) location.replace(saved.syncUrl);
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
      if (saved.syncUrl) location.replace(saved.syncUrl);
      return snapshot;
    },
    async trackProductView(productId, eventId) {
      await initializePersonalization();
      const account = snapshot.accountAllowed && !snapshot.accountPending;
      const browser = snapshot.choice === 'granted' && !snapshot.pending && snapshot.synced;
      if (!account && !browser) return;
      return send('/events/browse', { productId, eventId, timestamp: new Date().toISOString(),
        consentVersion: snapshot.version || 0, accountConsentVersion: account ? snapshot.accountVersion : 0 }).catch(() => {});
    },
  };
}
