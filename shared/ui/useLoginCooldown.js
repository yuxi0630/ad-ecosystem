import { useEffect, useState } from 'react';

const key = 'login-cooldown-until';
function storedDeadline() {
  try { return Number(localStorage.getItem(key)) || 0; } catch { return 0; }
}

export function useLoginCooldown(register) {
  const [until, setUntil] = useState(storedDeadline);
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    const sync = () => { setUntil(storedDeadline()); setNow(Date.now()); };
    window.addEventListener('storage', sync);
    return () => { clearInterval(timer); window.removeEventListener('storage', sync); };
  }, []);
  const remaining = register ? 0 : Math.max(0, Math.ceil((until - now) / 1000));
  function start(error) {
    if (register || error.status !== 429) return false;
    const seconds = Number(error.retryAfterSeconds);
    const deadline = Date.now() + (Number.isFinite(seconds) && seconds > 0 ? seconds : 600) * 1000;
    setUntil(deadline);
    setNow(Date.now());
    try { localStorage.setItem(key, String(deadline)); } catch { /* Server still enforces the lock. */ }
    return true;
  }
  return {
    locked: remaining > 0,
    message: remaining > 0 ? `用户名或密码连续错误5次，请等待 ${Math.floor(remaining / 60)}分${String(remaining % 60).padStart(2, '0')}秒后重新登录` : '',
    start,
  };
}
