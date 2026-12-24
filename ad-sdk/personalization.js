export function createPersonalization(request) {
  const send = (path, body) => request(path, { method: 'POST', body });
  let initialization;

  function initializePersonalization() {
    initialization ??= request('/identity/consent').then(async preference => {
      if (!preference.needsSync) return preference;

      const saved = await send('/identity/consent', {
        returnPath: location.pathname + location.search + location.hash,
      });
      if (!saved.syncUrl) return saved;

      location.replace(saved.syncUrl);
      return { ...saved, redirecting: true };
    }).catch(() => ({ choice: 'unset' }));
    return initialization;
  }

  return {
    initializePersonalization,
    async trackProductView(productId, eventId) {
      const preference = await initializePersonalization();
      if (preference.redirecting || preference.choice !== 'granted') return;
      return send('/events/browse', { productId, eventId, timestamp: new Date().toISOString() }).catch(() => {});
    },
  };
}
