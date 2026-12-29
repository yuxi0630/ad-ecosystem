import { useEffect, useRef } from 'react';

export default function MediaAdminConfirmation({ confirmation, section, definition, pending, onCancel, onConfirm }) {
  const dialog = useRef(null);
  useEffect(() => { dialog.current.showModal(); }, []);
  return <dialog ref={dialog} className="mp-confirmation" aria-labelledby="mp-confirm-title" aria-describedby="mp-confirm-detail"
    onCancel={event => { event.preventDefault(); if (!pending) onCancel(); }}>
    <h2 id="mp-confirm-title">确认{confirmation.label}{definition.title}？</h2>
    <p id="mp-confirm-detail">{section === 'users' ? `账号：${confirmation.row.username}。${confirmation.row.enabled ? '停用后现有登录会话将失效。' : '启用后该用户可以重新登录。'}`
      : section === 'content' ? (confirmation.row.hidden ? '恢复后将重新展示在前台。' : '隐藏后将从前台隐藏，可以恢复显示。') : confirmation.row.hidden ? '恢复后评论会重新显示；所属内容若仍隐藏，评论也不会在前台显示。' : '隐藏后评论不再在前台显示，可以恢复。'}</p>
    <div className="mp-confirm-actions"><button autoFocus className="mp-neutral" disabled={pending} onClick={onCancel}>取消</button>
      <button className="mp-primary" disabled={pending} onClick={onConfirm}>{pending ? '处理中…' : '确认' + confirmation.label}</button></div>
  </dialog>;
}
