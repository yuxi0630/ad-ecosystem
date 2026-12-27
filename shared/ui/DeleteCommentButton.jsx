import { useState } from 'react';
import './delete-comment.css';

export default function DeleteCommentButton({ onDelete }) {
  const [confirm, setConfirm] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function remove() {
    if (busy) return;
    setBusy(true); setError('');
    try { await onDelete(); setConfirm(false); }
    catch (exception) { setError(exception.message || '删除失败，请重试'); }
    finally { setBusy(false); }
  }
  return <div className="comment-removal">
    {confirm ? <><span>确认删除？</span><button type="button" disabled={busy} onClick={remove}>{busy ? '删除中…' : '确认'}</button><button type="button" disabled={busy} onClick={() => { setConfirm(false); setError(''); }}>取消</button></>
      : <button className="comment-trash" type="button" aria-label="删除评论" title="删除评论" onClick={() => setConfirm(true)}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7" /></svg>
      </button>}
    {error && <span role="alert">{error}</span>}
  </div>;
}
