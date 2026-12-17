import { useState } from 'react';
import { useConsent } from '../hooks/useConsent.js';
export default function Consent() {
  const { consent, setConsent } = useConsent();
  const [open, setOpen] = useState(false);
  function choose(value) { setConsent(value); setOpen(false); }
  if (consent !== 'unset' && !open) return <button className="privacy-settings" onClick={() => setOpen(true)}>隐私设置</button>;
  return <aside className="consent" aria-label="隐私设置"><span>是否允许个性化广告？<small>当前仅保存演示偏好，不采集或上报浏览行为。</small></span><button onClick={() => choose('granted')}>允许</button><button className="secondary" onClick={() => choose('denied')}>{consent === 'granted' ? '撤回授权' : '拒绝'}</button>{consent !== 'unset' && <button className="secondary" onClick={() => setOpen(false)}>关闭</button>}</aside>;
}
