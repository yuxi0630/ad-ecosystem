import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { mutate } from '../../api/business.js';
export default function Account({
  register = false,
  profile = false
}) {
  const {
    user,
    login,
    update
  } = useShopSession();
  const [error, E] = useState(''),
    [notice, N] = useState('');
  const navigate = useNavigate();
  return <section className="account panel"><small>QIWU / ACCOUNT</small><h1>{profile ? '个人资料' : register ? '加入栖物' : '欢迎回来'}</h1><p>演示账号 consumer / merchant，密码 demo123。新注册演示账号使用相同密码。</p><form onSubmit={async e => {
      e.preventDefault();
      const b = Object.fromEntries(new FormData(e.currentTarget));
      try {
        if (profile) {
          await update(b);
          N('演示资料已更新');
        } else if (register) {
          await mutate('register', b);
          navigate('/login');
        } else {
          await login(b);
          navigate('/');
        }
      } catch (err) {
        E(err.message);
      }
    }}>{profile ? <label>昵称<input name="nickname" required defaultValue={user?.nickname} /></label> : <><label>用户名<input name="username" required minLength={3} /></label><label>密码<input type="password" name="password" required minLength={6} /></label>{register && <label>身份<select name="role"><option value="CONSUMER">消费者</option><option value="MERCHANT">商家</option></select></label>}</>}{error && <p role="alert">{error}</p>}{notice && <p role="status">{notice}</p>}<button>保存{profile ? '资料' : register ? '并注册' : '并登录'}</button></form><Link to={register ? '/login' : '/register'}>{register ? '返回登录' : '注册新账号'}</Link></section>;
}
