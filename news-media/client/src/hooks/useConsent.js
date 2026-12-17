import { useState } from 'react';
export function useConsent() {
  const [consent, S] = useState(localStorage.getItem('news-media-consent') || 'unset');
  function setConsent(v) {
    localStorage.setItem('news-media-consent', v);
    S(v);
  }
  return {
    consent,
    setConsent
  };
}
