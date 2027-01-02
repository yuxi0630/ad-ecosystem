import { useLoginCooldown } from '../../../../../shared/ui/useLoginCooldown.js';
import RegistrationAuthorization from '../../../../../shared/ui/RegistrationAuthorization.jsx';
import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import BackLink from '../../components/BackLink.jsx';
import '../../../../../shared/ui/password-visibility.css';

export default function AuthPage({ auth, register = false }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [channel, setChannel] = useState('email');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmation, setShowConfirmation] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();
  const authorizationReturn = new URLSearchParams(location.search).get('returnTo');
  const destination = authorizationReturn?.startsWith('/publisher-authorization?') ? authorizationReturn : location.state?.from;
  const from = typeof destination === 'string' && destination.startsWith('/') && !destination.startsWith('//')
    ? destination : '/';
  const label = register ? '注册' : '登录';
  const cooldown = useLoginCooldown(register);
  if (auth.user) return <Navigate replace to={from} />;

  async function submit(event) {
    event.preventDefault();
    if (cooldown.locked) return;
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    if (register && fields.password !== fields.confirmPassword) {
      setError('两次输入的密码不一致。');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await auth.authenticate(register ? 'register' : 'login', {
        username: fields.username, password: fields.password, ...(register && {
          nickname: fields.nickname, advertisingAuthorized: fields.advertisingAuthorized === 'on', contact: { channel, recipient: fields.recipient.trim() },
        }),
      });
      navigate(from, { replace: true });
    } catch (error) {
      setError(cooldown.start(error) ? '' : error.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="auth-page" aria-label={label + '拾光'}>
      <BackLink />
      <nav className="auth-tabs" aria-label="账号操作">
        <Link to="/login" state={location.state} aria-current={!register ? 'page' : undefined}>登录</Link>
        <Link to="/register" state={location.state} aria-current={register ? 'page' : undefined}>注册</Link>
      </nav>
      <form className="auth-form" onSubmit={submit}>
        <div className={register ? 'auth-pair' : undefined}>
          <label>用户名<input name="username" disabled={cooldown.locked} autoComplete="username" required maxLength={register ? 24 : undefined}
            placeholder={register ? '3–24 位字母、数字或下划线' : '输入用户名'} /></label>
          {register && <label>昵称<input name="nickname" autoComplete="nickname" required maxLength={24} placeholder="在社区显示的名字" /></label>}
        </div>
        <div className={register ? 'auth-pair' : undefined}>
          <div className="auth-password">
            <label>密码<input id="social-password" name="password" disabled={cooldown.locked} type={showPassword ? 'text' : 'password'}
              autoComplete={register ? 'new-password' : 'current-password'} required minLength={register ? 6 : undefined}
              maxLength={register ? 64 : undefined} placeholder={register ? '至少 6 个字符' : '输入密码'} /></label>
            <button className="password-visibility" type="button" aria-controls="social-password"
              aria-label={showPassword ? '隐藏密码' : '显示密码'} data-password-visible={showPassword}
              onClick={() => setShowPassword(value => !value)} />
          </div>
          {register && <div className="auth-password">
            <label>确认密码<input id="social-password-confirmation" name="confirmPassword" type={showConfirmation ? 'text' : 'password'}
              autoComplete="new-password" required maxLength={64} placeholder="再次输入密码" /></label>
            <button className="password-visibility" type="button" aria-controls="social-password-confirmation"
              aria-label={showConfirmation ? '隐藏确认密码' : '显示确认密码'} data-password-visible={showConfirmation}
              onClick={() => setShowConfirmation(value => !value)} />
          </div>}
        </div>
        {register && <div className="auth-pair auth-contact">
          <label>联系方式<select value={channel} onChange={event => setChannel(event.target.value)}>
            <option value="email">邮箱</option><option value="phone">手机号</option>
          </select></label>
          <label>{channel === 'email' ? '邮箱' : '手机号'}<input key={channel} name="recipient" required
            type={channel === 'email' ? 'email' : 'tel'} autoComplete={channel === 'email' ? 'email' : 'tel'}
            placeholder={channel === 'email' ? 'name@example.com' : '输入手机号'}
            maxLength={channel === 'email' ? 254 : 16} /></label>
        </div>}
      {register && <RegistrationAuthorization />}
        {(cooldown.message || error || auth.error) && <p className="error" role="alert">{cooldown.message || error || auth.error}</p>}
        <button className="activity-primary" disabled={busy || auth.loading || cooldown.locked}>{busy ? '处理中…' : label}</button>
      </form>
    </section>
  );
}
