import { useState } from 'react';
import './password-change.css';

export default function PasswordChangeForm({ request }) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  async function save(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const body = Object.fromEntries(new FormData(form));
    setError(''); setNotice('');
    if (body.newPassword !== body.confirmPassword) { setError('两次输入的新密码不一致'); return; }
    setPending(true);
    try {
      await request('/account/password', { method: 'PUT', body });
      form.reset(); setNotice('密码已修改，请重新登录');
      window.location.replace('/login');
    } catch (exception) { setError(exception.message); }
    finally { setPending(false); }
  }
  return <form className="password-change" onSubmit={save}>
    <h2>修改密码</h2>
    <label>当前密码<input type="password" name="currentPassword" autoComplete="current-password" required maxLength={72} /></label>
    <label>新密码<input type="password" name="newPassword" autoComplete="new-password" placeholder="至少 6 位" required minLength={6} maxLength={72} /></label>
    <label>确认新密码<input type="password" name="confirmPassword" autoComplete="new-password" placeholder="再次输入新密码" required minLength={6} maxLength={72} /></label>
    {error && <p role="alert">{error}</p>}
    {notice && <p role="status">{notice}</p>}
    <button disabled={pending}>{pending ? '保存中…' : '保存新密码'}</button>
  </form>;
}
