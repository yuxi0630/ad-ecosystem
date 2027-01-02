import { createEventQueue } from './event-queue.js';

export function createTracking(request) {
  const queue = createEventQueue(request);
  const event = deliveryId => ({ deliveryId, eventId: crypto.randomUUID(), timestamp: new Date().toISOString() });

  return {
    trackImpression(element, deliveryId, onQueued) {
      // The site client reuses/collapses this prefetch across placements and rotations.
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
          void queue.enqueue('impression', event(deliveryId));
          onQueued?.();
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
      return queue.enqueue('click', event(deliveryId));
    },
  };
}
