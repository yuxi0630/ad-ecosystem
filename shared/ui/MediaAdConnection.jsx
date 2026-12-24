import { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useSearchParams } from 'react-router-dom';
import './publisher-authorization.css';
import './media-ad-connection.css';

export default function MediaAdConnection({ request }) {
  const [params] = useSearchParams();
  const location = useLocation();
  const createSlot = params.get('intent') === 'create-slot';
  const [info, setInfo] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loginForm, setLoginForm] = useState(false);
  const started = useRef(false);
  const [showPassword, setShowPassword] = useState(false);

  useEffect(() => {
    let active = true;
    request('/ad-platform/authorization').then(value => { if (active) setInfo(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request]);

  const connect = useCallback(async () => {
    setBusy(true);
    setError('');
    try {
      const { authorizationUrl } = await request('/ad-platform' + (createSlot ? '?intent=create-slot' : ''), { method: 'POST' });
      window.location.assign(authorizationUrl);
    } catch (failure) { setError(failure.message); setBusy(false); }
  }, [request, createSlot]);

  useEffect(() => {
    if (!createSlot || !info?.isAdministrator || started.current) return;
    started.current = true;
    connect();
  }, [createSlot, info, connect]);

  async function login(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    try {
      if (info.signedIn) await request('/auth/logout', { method: 'POST' });
      await request('/auth/login', { method: 'POST', body: fields });
      window.location.replace(location.pathname + location.search);
    } catch (failure) { setError(failure.message); setBusy(false); }
  }

  const failed = ['invalid', 'failed'].includes(params.get('adConnection'));
  return <main className="publisher-authorization" aria-labelledby="media-connection-title">
    <div className="publisher-authorization-layout"><section className="publisher-authorization-card">
      <h1 id="media-connection-title">授权媒体接入</h1>
      <p className="publisher-authorization-intro">允许广告管理平台为本站提供广告服务</p>
      {!info && !error && <p role="status">正在读取授权信息…</p>}
      {info && <>
        <dl className="publisher-authorization-details">
          <div><dt>媒体网站</dt><dd>{info.websiteUrl}</dd></div>
          {info.isAdministrator && <div><dt>管理员</dt><dd>{info.username}</dd></div>}
        </dl>
        <div className="publisher-authorization-scope">
          <h2>授权范围</h2>
          <ul><li><strong>请求本站广告</strong><span>为已创建的广告位获取广告内容</span></li>
            <li><strong>上报曝光与点击</strong><span>记录广告展示和点击，用于统计与结算</span></li></ul>
        </div>
        {!info.isAdministrator && loginForm && <form id="media-connection-login" className="media-connection-login" onSubmit={login}>
          <label>管理员账号<input name="username" autoComplete="username" required maxLength={24} placeholder="输入网站管理员账号" /></label>
          <label>密码<div className="media-connection-password"><input name="password" type={showPassword ? 'text' : 'password'} autoComplete="current-password" required maxLength={72} placeholder="输入密码" />
            <button type="button" onClick={() => setShowPassword(value => !value)} aria-label={showPassword ? '隐藏密码' : '显示密码'}>{showPassword ? '隐藏' : '显示'}</button></div></label>
        </form>}
        {info.signedIn && !info.isAdministrator && <p className="publisher-authorization-error" role="alert">当前账号无管理员权限，请使用管理员账号继续。</p>}
      </>}
      {(error || failed) && <p className="publisher-authorization-error" role="alert">{error || '授权未完成，请重新发起。'}</p>}
      {info && <div className="publisher-authorization-actions">
        <a className="publisher-authorization-cancel" href={info.cancelUrl}>取消</a>
        {info.isAdministrator ? <button className="publisher-authorization-approve" disabled={busy} onClick={connect}>{busy ? '正在前往授权…' : '继续授权'}</button>
          : loginForm ? <button className="publisher-authorization-approve" form="media-connection-login" type="submit" disabled={busy}>{busy ? '正在登录…' : '登录并继续授权'}</button>
            : <button className="publisher-authorization-approve" onClick={() => setLoginForm(true)}>管理员登录并继续</button>}
      </div>}
    </section></div>
  </main>;
}
