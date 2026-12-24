import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { request } from '../../api/request.js';
import './auth.css';

export default function RegistrationAuthorizationResult() {
  const [params] = useState(() => new URLSearchParams(window.location.search));
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const pending = useRef(null);
  useEffect(() => {
    let active = true;
    if (!params.get('request') || !params.get('code')) return;
    window.history.replaceState(null, '', window.location.pathname);
    if (!pending.current) pending.current = request('/auth/register/complete', {
      method: 'POST', body: { request: params.get('request'), code: params.get('code') },
    });
    pending.current.then(value => { if (active) setResult(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [params]);
  const missing = !params.get('request') || !params.get('code');
  return <main className="auth-page"><section className="auth-panel">
    <div className="auth-brand">广告管理平台</div>
    <h1>{result?.authorized ? '网站授权成功' : '确认网站授权'}</h1>
    {result?.authorized ? <>
      <p className="auth-notice" role="status">注册成功，入驻申请已提交。审核通过后将自动连接广告服务，无需再次授权。</p>
      <Link className="auth-submit" to="/login">前往登录</Link>
    </> : result ? <>
      <p className="auth-notice">已取消授权，未创建平台账号。</p><Link to="/register">返回注册</Link>
    </> : error || missing ? <>
      <p className="auth-notice auth-error" role="alert">{error || '缺少授权结果，请重新发起注册。'}</p><Link to="/register">返回注册</Link>
    </> : <p role="status">正在验证网站授权并提交入驻申请…</p>}
  </section></main>;
}
