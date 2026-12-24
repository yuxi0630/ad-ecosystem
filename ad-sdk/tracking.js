export function createTracking(request) {
  const send = (path, body) => request(path, { method: 'POST', body });
  const event = deliveryId => ({ deliveryId, eventId: crypto.randomUUID(), timestamp: new Date().toISOString() });

  return {
    trackImpression(element, deliveryId) {
      // Prepare before navigation so the first click can use a keepalive request.
      request('/auth/csrf').catch(() => {});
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
