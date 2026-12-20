import { useEffect, useState } from 'react';
import { advertising } from '../api/advertising.js';

export function useConsent() {
  const [consent, update] = useState('unset');
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    advertising.consent().then(value => {
      if (active) update(current => current === 'unset' ? value.choice : current);
    }).catch(() => {});
    return () => { active = false; };
  }, []);

  async function setConsent(value) {
    try {
      setError('');
      update(await advertising.syncCookie(value));
      window.dispatchEvent(new Event('ad-consent-change'));
      return true;
    } catch (exception) {
      setError(exception.message);
      return false;
    }
  }

  return { consent, setConsent, error };
}
