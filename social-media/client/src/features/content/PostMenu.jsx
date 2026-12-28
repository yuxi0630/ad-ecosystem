import { useEffect, useRef, useState } from 'react';
import './post-menu.css';

export default function PostMenu({ onDelete }) {
  const [open, setOpen] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const container = useRef(null);
  const trigger = useRef(null);
  useEffect(() => {
    if (!open) return;
    function close(event) {
      if (busy) return;
      if (event.type === 'keydown' && event.key !== 'Escape') return;
      if (event.type === 'pointerdown' && container.current?.contains(event.target)) return;
      setOpen(false); setConfirming(false); setError('');
      if (event.type === 'keydown') trigger.current?.focus();
    }
    document.addEventListener('pointerdown', close);
    document.addEventListener('keydown', close);
    return () => {
      document.removeEventListener('pointerdown', close);
      document.removeEventListener('keydown', close);
    };
  }, [open, busy]);
  async function remove() {
    if (busy) return;
    setBusy(true); setError('');
    try { await onDelete(); setOpen(false); }
    catch (exception) { setError(exception.message || '删除失败，请重试'); }
    finally { setBusy(false); }
  }
  return <div className="post-menu" ref={container}>
    <button className="post-menu-trigger" ref={trigger} type="button" disabled={busy} aria-label="动态操作" aria-expanded={open}
      onClick={() => { setOpen(!open); setConfirming(false); setError(''); }}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.6" /><circle cx="12" cy="12" r="1.6" /><circle cx="19" cy="12" r="1.6" /></svg>
    </button>
    {open && <div className="post-menu-panel" role="dialog" aria-label="动态操作">
      {confirming ? <><strong>删除这条动态？</strong><p>删除后，其他人将无法查看这条动态及其评论。</p>
        <div className="post-menu-confirm"><button type="button" disabled={busy} onClick={() => setConfirming(false)}>取消</button>
          <button className="post-menu-delete" type="button" disabled={busy} onClick={remove}>{busy ? '删除中…' : '确认删除'}</button></div></>
        : <button className="post-menu-delete post-menu-option" type="button" onClick={() => setConfirming(true)}>
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" aria-hidden="true"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7" /></svg>删除动态</button>}
      {error && <p className="post-menu-error" role="alert">{error}</p>}
    </div>}
  </div>;
}
