import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { mutate } from '../../api/business.js';
import '../../../../../shared/ui/password-visibility.css';

export default function Account({ register = false, profile = false }) {
  const { user, login, update } = useShopSession();
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [pending, setPending] = useState(false);
  const [channel, setChannel] = useState('email');
  const [showPassword, setShowPassword] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const action = profile ? '保存资料' : register ? '注册' : '登录';

  async function submit(event) {
    event.preventDefault();
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    setError('');
    setNotice('');
    setPending(true);
    try {
      if (profile) {
        await update(fields);
        setNotice('资料已更新');
      } else if (register) {
        const { username, password, recipient } = fields;
        const contact = { channel, recipient: recipient.trim() };
        await mutate('register', { username, password, contact });
        await login({ username, password });
        navigate('/', { replace: true });
      } else {
        await login(fields);
        const target=location.state?.from || new URLSearchParams(location.search).get('returnTo');
        navigate(typeof target==='string' && target.startsWith('/') && !target.startsWith('//') ? target : '/');
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
    }
  }

  return <section className={profile ? 'account' : 'account account--auth'}
    aria-labelledby={profile ? 'account-title' : undefined} aria-label={profile ? undefined : action + '栖物优选'}>
    <div className="account-content">
      {profile ? <h1 id="account-title">个人资料</h1> : <>
        <Link className="account-back" to="/"><span aria-hidden="true">←</span> 返回商城</Link>
        <nav className="account-nav" aria-label="商城账号">
          <Link to="/login" aria-current={!register ? 'page' : undefined}>登录</Link>
          <Link to="/register" aria-current={register ? 'page' : undefined}>注册</Link>
        </nav>
      </>}
      <form className="account-form" onSubmit={submit}>
        {profile ? <label>昵称<input name="nickname" required defaultValue={user?.nickname} autoComplete="nickname" /></label> : <>
          <label>用户名<input name="username" required minLength={3} maxLength={64} autoComplete="username"
            pattern={register ? '[A-Za-z0-9_]{3,64}' : undefined}
            placeholder={register ? '3–64 位字母、数字或下划线' : '输入用户名'} /></label>
          <div className="account-password">
            <label>密码<input id="shop-password" type={showPassword ? 'text' : 'password'} name="password" required minLength={6}
              maxLength={72} placeholder={register ? '至少 6 个字符' : '输入密码'}
              autoComplete={register ? 'new-password' : 'current-password'} /></label>
            <button className="password-visibility" type="button" aria-controls="shop-password"
              aria-label={showPassword ? '隐藏密码' : '显示密码'} data-password-visible={showPassword}
              onClick={() => setShowPassword(value => !value)} />
          </div>
          {register && <div className="account-fields account-fields--contact">
            <label>联系方式<select value={channel} onChange={event => setChannel(event.target.value)}>
              <option value="email">邮箱</option><option value="phone">手机号</option>
            </select></label>
            <label>{channel === 'email' ? '邮箱' : '手机号'}<input key={channel} name="recipient" required
              type={channel === 'email' ? 'email' : 'tel'} autoComplete={channel === 'email' ? 'email' : 'tel'}
              placeholder={channel === 'email' ? 'name@example.com' : '输入手机号'}
              maxLength={channel === 'email' ? 254 : 16} /></label>
          </div>}
        </>}
        {error && <p role="alert">{error}</p>}
        {notice && <p role="status">{notice}</p>}
        <button type="submit" disabled={pending}>{pending ? '提交中…' : action}</button>
      </form>
    </div>
  </section>;
}
