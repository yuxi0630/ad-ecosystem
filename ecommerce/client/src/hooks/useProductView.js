import { useEffect, useRef } from 'react';
import { usePersonalization } from '../../../../shared/ui/usePersonalization.js';
import { advertising } from '../api/advertising.js';

export function useProductView(productId) {
  const lastProduct = useRef(null);
  const preference = usePersonalization(advertising);
  useEffect(() => {
    const account = preference.accountAllowed && !preference.accountPending;
    const browser = preference.choice === 'granted' && !preference.pending && preference.synced;
    if (!account && !browser) {
      lastProduct.current = null;
      return;
    }
    const view = `${productId}:${account ? 'account:' + preference.accountVersion : 'browser:' + preference.version}`;
    if (lastProduct.current !== view) {
      lastProduct.current = view;
      advertising.trackProductView(productId, crypto.randomUUID());
    }
  }, [productId, preference.choice, preference.pending, preference.synced, preference.version, preference.accountAllowed, preference.accountPending, preference.accountVersion]);
}
