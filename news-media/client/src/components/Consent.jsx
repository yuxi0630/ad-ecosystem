import { useState } from 'react';
import { useConsent } from '../hooks/useConsent.js';

export default function Consent() {
  const { consent, setConsent, error } = useConsent();
  const [open, setOpen] = useState(false);
  const [pending, setPending] = useState(false);

  async function choose(value) {
    setPending(true);
    if (await setConsent(value)) setOpen(false);
    setPending(false);
  }

  if (consent !== 'unset' && !open) return <button className="privacy-settings" onClick={() => setOpen(true)}>隐私设置</button>;
  return <aside className="consent" aria-label="隐私设置">
    <span>是否允许个性化广告？<small>允许后可使用商品浏览记录匹配广告，您可以随时撤回。</small></span>
    <button disabled={pending} onClick={() => choose('granted')}>允许</button>
    <button disabled={pending} className="secondary" onClick={() => choose('denied')}>{consent === 'granted' ? '撤回授权' : '拒绝'}</button>
    {consent !== 'unset' && <button className="secondary" onClick={() => setOpen(false)}>关闭</button>}
    {error && <small role="alert">{error}</small>}
  </aside>;
}
