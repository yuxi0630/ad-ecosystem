import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { mutate } from '../../api/business.js';

export default function Account({ register = false, profile = false }) {
  const { user, login, update } = useShopSession();
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [pending, setPending] = useState(false);
  const navigate = useNavigate();
  const title = profile ? '个人资料' : register ? '加入栖物' : '欢迎回来';
  const action = profile ? '保存资料' : register ? '注册账号' : '登录';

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
        await mutate('register', fields);
        navigate('/login');
      } else {
        await login(fields);
        navigate('/');
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
    }
  }

  return <section className="account" aria-labelledby="account-title">
    {!profile && <div className="account-visual">
      <img src="/edition-photos/pexels-30350497.jpg" alt="" />
      <Link to="/"><span aria-hidden="true">←</span> 返回商城</Link>
    </div>}
    <div className="account-content">
      {!profile && <nav className="account-nav" aria-label="商城账号">
        <Link to="/login" aria-current={!register ? 'page' : undefined}>登录</Link>
        <Link to="/register" aria-current={register ? 'page' : undefined}>注册</Link>
      </nav>}
      <h1 id="account-title">{title}</h1>
      <form className="account-form" onSubmit={submit}>
        {profile ? <label>昵称<input name="nickname" required defaultValue={user?.nickname} autoComplete="nickname" /></label> : <>
          <label>用户名<input name="username" required minLength={3} autoComplete="username" /></label>
          <label>密码<input type="password" name="password" required minLength={6}
            autoComplete={register ? 'new-password' : 'current-password'} /></label>
          {register && <label>身份<select name="role">
            <option value="CONSUMER">消费者</option>
            <option value="MERCHANT">商家</option>
          </select></label>}
        </>}
        {error && <p role="alert">{error}</p>}
        {notice && <p role="status">{notice}</p>}
        <button disabled={pending}>{pending ? '提交中…' : action}</button>
      </form>
    </div>
  </section>;
}
