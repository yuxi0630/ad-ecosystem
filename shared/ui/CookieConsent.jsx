import { useEffect, useState } from 'react';
import { usePersonalization } from './usePersonalization.js';
import './cookie-consent.css';

export default function CookieConsent({ advertising, accountKey = 'guest' }) {
  const preference = usePersonalization(advertising);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => { advertising.initializePersonalization(); }, [advertising]);
  useEffect(() => { advertising.refreshPersonalization(); }, [advertising, accountKey]);
  useEffect(() => {
    const refresh = () => advertising.refreshPersonalization();
    window.addEventListener('focus', refresh);
    const timer = preference.connectionReady !== false && (preference.pending || preference.accountPending)
      ? setInterval(refresh, 5000) : null;
    return () => { window.removeEventListener('focus', refresh); clearInterval(timer); };
  }, [advertising, preference.pending, preference.accountPending, preference.connectionReady]);

  async function choose(choice) {
    setBusy(true);
    setError('');
    try { await advertising.setPersonalization(choice); }
    catch (exception) { setError(exception.message || '保存失败，请重试'); }
    finally { setBusy(false); }
  }

  // The local choice is authoritative for this banner; platform delivery retries in the background.
  if (!preference.loaded || preference.choice !== 'unset') return null;
  return <section className="cookie-consent" aria-label="Cookie 使用提示">
    <div className="cookie-consent-copy">
      <strong>Cookie 使用说明</strong>
      <p>Cookie 帮助我们保持登录状态、记住您的选择，并结合浏览偏好提供更合适的内容与推广。您也可以仅使用必要 Cookie。</p>
      {(error || preference.unavailable) && <p role="alert">{error || '暂时无法读取 Cookie 选择，请稍后重试。'}</p>}
    </div>
    <div className="cookie-consent-actions">
      <button type="button" className="cookie-consent-accept" disabled={busy} onClick={() => choose('granted')}>接受全部 Cookie</button>
      <button type="button" disabled={busy} onClick={() => choose('denied')}>仅使用必要 Cookie</button>
    </div>
  </section>;
}
