import { useState } from 'react';
export function useConsent() {
  const [consent, S] = useState(localStorage.getItem('social-media-consent') || 'unset');
  function setConsent(v) {
    localStorage.setItem('social-media-consent', v);
    S(v);
  }
  return {
    consent,
    setConsent
  };
}
