import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { mockMode } from '../../api/request.js';

export default function AuthPage({ auth, register = false }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const location = useLocation();
  const navigate = useNavigate();
  const destination = location.state?.from;
  const from = typeof destination === 'string' && destination.startsWith('/') && !destination.startsWith('//')
    ? destination
    : '/profile';
  const label = register ? '注册' : '登录';
  if (auth.user) return <Navigate replace to={from} />;

  async function submit(event) {
    event.preventDefault();
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    if (register && fields.password !== fields.confirmPassword) {
      setError('两次输入的密码不一致。');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await auth.authenticate(register ? 'register' : 'login', {
        username: fields.username, password: fields.password, ...(register && { nickname: fields.nickname }),
      });
      navigate(from, { replace: true });
    } catch (error) {
      setError(error.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="auth-page" aria-labelledby="auth-title">
      <h1 id="auth-title">{label}拾光</h1>
      <form className="auth-form" onSubmit={submit}>
        <label>用户名<input name="username" autoComplete="username" required maxLength={24} /></label>
        {register && <label>昵称<input name="nickname" autoComplete="nickname" required maxLength={24} /></label>}
        <label>密码<input name="password" type="password" autoComplete={register ? 'new-password' : 'current-password'} required minLength={register ? 6 : undefined} maxLength={64} /></label>
        {register && <label>确认密码<input name="confirmPassword" type="password" autoComplete="new-password" required maxLength={64} /></label>}
        {(error || auth.error) && <p className="error" role="alert">{error || auth.error}</p>}
        <button className="activity-primary" disabled={busy || auth.loading}>{busy ? '处理中…' : label}</button>
      </form>
      <p className="auth-switch">{register ? '已有账号？' : '还没有账号？'}<Link to={register ? '/login' : '/register'} state={location.state}>{register ? '去登录' : '去注册'}</Link></p>
      {mockMode && <p className="auth-note">{register ? '请设置仅用于本机演示的密码。' : '演示账号 demo，密码 demo123。'}</p>}
    </section>
  );
}
