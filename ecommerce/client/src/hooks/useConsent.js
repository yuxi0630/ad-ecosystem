import { useState } from 'react';
export function useConsent() {
  const [consent, S] = useState(localStorage.getItem('ecommerce-consent') || 'unset');
  function setConsent(v) {
    localStorage.setItem('ecommerce-consent', v);
    S(v);
  }
  return {
    consent,
    setConsent
  };
}
