import { useLoginCooldown } from '../../../../../shared/ui/useLoginCooldown.js';
import RegistrationAuthorization from '../../../../../shared/ui/RegistrationAuthorization.jsx';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { request } from '../../api/request.js';
import '../../../../../shared/ui/password-visibility.css';

export default function ReaderAccount({ register, onLogin }) {
  const [error, setError] = useState('');
  const [pending, setPending] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [channel, setChannel] = useState('email');
  const { state, search } = useLocation();
  const authorizationReturn = new URLSearchParams(search).get('returnTo');
  const returnTo = authorizationReturn?.startsWith('/publisher-authorization?') ? authorizationReturn : null;
  const navigate = useNavigate();

  const cooldown = useLoginCooldown(register);

  async function submit(event) {
    event.preventDefault();
    if (cooldown.locked) return;
    const { username, password, recipient, advertisingAuthorized } = Object.fromEntries(new FormData(event.currentTarget));
    const contact = register ? { channel, recipient: recipient.trim() } : null;
    setPending(true);
    setError('');
    try {
      const { user } = await request(register ? '/auth/register' : '/auth/login', {
        method: 'POST', body: register ? { username, password, contact, advertisingAuthorized: advertisingAuthorized === 'on' } : { username, password },
      });
      onLogin(user);
      navigate(returnTo || state?.from || '/', { replace: true });
    } catch (exception) {
      setError(cooldown.start(exception) ? '' : exception.message);
    } finally {
      setPending(false);
    }
  }

  return <section className="reader-account" aria-label={register ? '注册澄明资讯账号' : '登录澄明资讯'}>
    <Link className="reader-account-back" to="/"><span aria-hidden="true">←</span> 返回资讯首页</Link>
    <nav className="reader-account-tabs" aria-label="账号操作">
      <Link to="/login" state={state} aria-current={!register ? 'page' : undefined}>登录</Link>
      <Link to="/register" state={state} aria-current={register ? 'page' : undefined}>注册</Link>
    </nav>
    <form onSubmit={submit}>
      <label className="reader-field">用户名
        <input name="username" disabled={cooldown.locked} autoComplete="username" required pattern={register ? "[A-Za-z0-9_]{3,24}" : undefined}
          title={register ? "3 至 24 位英文字母、数字或下划线" : undefined} placeholder={register ? '3–24 位字母、数字或下划线' : '输入用户名'} />
      </label>
      <div className="reader-field">
        <label htmlFor="reader-password">密码</label>
        <div className="reader-password">
          <input id="reader-password" name="password" disabled={cooldown.locked} type={showPassword ? 'text' : 'password'}
            autoComplete={register ? 'new-password' : 'current-password'} required minLength={register ? 6 : undefined} maxLength={register ? 72 : undefined}
            placeholder={register ? '至少 6 个字符' : '输入密码'} />
          <button className="password-visibility" type="button" aria-controls="reader-password"
            aria-label={showPassword ? '隐藏密码' : '显示密码'} data-password-visible={showPassword}
            onClick={() => setShowPassword(value => !value)} />
        </div>
      </div>
      {register && <div className="reader-contact">
        <label className="reader-field">联系方式
          <select value={channel} onChange={event => setChannel(event.target.value)}>
            <option value="email">邮箱</option><option value="phone">手机号</option>
          </select>
        </label>
        <label className="reader-field">{channel === 'email' ? '邮箱地址' : '手机号码'}
          <input key={channel} name="recipient" type={channel === 'email' ? 'email' : 'tel'}
            autoComplete={channel === 'email' ? 'email' : 'tel'} required maxLength={channel === 'email' ? 254 : 16}
            placeholder={channel === 'email' ? 'name@example.com' : '手机号或带国家区号的号码'} />
        </label>
      </div>}
      {register && <RegistrationAuthorization />}
      {(cooldown.message || error) && <p className="reader-account-error" role="alert">{cooldown.message || error}</p>}
      <button className="reader-account-submit" disabled={pending || cooldown.locked}>{pending ? '提交中…' : register ? '注册' : '登录'}</button>
    </form>
  </section>;
}
