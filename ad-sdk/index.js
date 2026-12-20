export function init({ request }) {
  const send = (path, body) => request(path, { method: 'POST', body });
  const event = deliveryId => ({ deliveryId, eventId: crypto.randomUUID(), timestamp: new Date().toISOString() });

  return {
    async syncCookie(choice) {
      const preference = await send('/identity/consent', {
        choice,
        returnPath: location.pathname + location.search + location.hash,
      });
      if (choice === 'granted' && preference.syncUrl) location.assign(preference.syncUrl);
      return preference.choice;
    },
    consent: () => request('/identity/consent'),
    trackProductView(productId, eventId) {
      return send('/events/browse', { productId, eventId, timestamp: new Date().toISOString() }).catch(() => {});
    },
    requestAd(slot, contextCategory = '') {
      return request('/ad?' + new URLSearchParams({ slot, contextCategory })).catch(() => null);
    },
    trackImpression(element, deliveryId) {
      if (!('IntersectionObserver' in window)) return () => {};
      let timer;
      let visible = false;
      const image = element.querySelector('img');

      const cancelTimer = () => {
        clearTimeout(timer);
        timer = undefined;
      };
      const check = () => {
        if (!visible || document.visibilityState !== 'visible' || !image?.complete || !image.naturalWidth) {
          cancelTimer();
          return;
        }
        if (timer) return;
        timer = setTimeout(() => {
          cleanup();
          send('/events/impression', event(deliveryId)).catch(() => {});
        }, 1000);
      };
      const observer = new IntersectionObserver(entries => {
        visible = entries[entries.length - 1].intersectionRatio >= 0.5;
        check();
      }, { threshold: 0.5 });
      const cleanup = () => {
        cancelTimer();
        observer.disconnect();
        image?.removeEventListener('load', check);
        document.removeEventListener('visibilitychange', check);
      };

      observer.observe(element);
      image?.addEventListener('load', check);
      document.addEventListener('visibilitychange', check);
      return cleanup;
    },
    trackClick(deliveryId) {
      return request('/events/click', { method: 'POST', body: event(deliveryId), keepalive: true }).catch(() => {});
    },
  };
}

