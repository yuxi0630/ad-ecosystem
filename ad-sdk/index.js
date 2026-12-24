import { createPersonalization } from './personalization.js';
import { createDelivery } from './delivery.js';
import { createTracking } from './tracking.js';

export function init({ request, siteCode }) {
  const personalization = createPersonalization(request);
  return {
    ...personalization,
    ...createDelivery({ request, siteCode, initializePersonalization: personalization.initializePersonalization }),
    ...createTracking(request),
  };
}
