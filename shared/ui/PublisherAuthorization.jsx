import { useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import './publisher-authorization.css';

export default function PublisherAuthorization({ request, advertiser = false }) {
  const location = useLocation();
  const registration = new URLSearchParams(location.search).get('request');
  const [info, setInfo] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const returnTo = location.pathname + location.search;

  useEffect(() => {
    let active = true;
    if (!registration) return;
    request('/publisher-authorization?request=' + encodeURIComponent(registration))
      .then(value => { if (active) setInfo(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request, registration]);

  async function decide(approved) {
    setBusy(true);
    setError('');
    try {
      const { returnUrl } = await request('/publisher-authorization', {
        method: 'POST', body: { request: registration, approved },
      });
      window.location.assign(returnUrl);
    } catch (failure) { setError(failure.message); setBusy(false); }
  }

  async function switchAccount() {
    setBusy(true);
    try {
      await request(advertiser ? '/logout' : '/auth/logout', { method: 'POST' });
      window.location.assign('/login?returnTo=' + encodeURIComponent(returnTo));
    } catch (failure) { setError(failure.message); setBusy(false); }
  }

  return <main className="publisher-authorization" aria-labelledby="publisher-authorization-title">
    <div className="publisher-authorization-layout">
    <div className="publisher-authorization-card">
      <h1 id="publisher-authorization-title">授权网站入驻</h1>
      <p className="publisher-authorization-intro">一次确认网站绑定与广告服务权限</p>
      {!registration && <p className="publisher-authorization-error" role="alert">缺少授权申请，请从广告平台注册页面发起。</p>}
      {registration && !info && !error && <p role="status">正在读取授权申请…</p>}
      {info && <>
        <dl className="publisher-authorization-details">
          <div><dt>授权网站</dt><dd>{info.websiteName}<small>{info.websiteUrl}</small></dd></div>
          <div><dt>平台账号</dt><dd>{info.username}<span className="publisher-authorization-tag">待绑定</span></dd></div>
        </dl>
        <div className="publisher-authorization-scope">
          <h2>本次授权内容</h2>
          <ul><li><strong>验证网站管理身份</strong><span>确认您有权代表该网站申请入驻</span></li>
            <li><strong>绑定广告平台账号</strong><span>允许上述账号为本站提交入驻申请</span></li>
            <li><strong>接入广告服务</strong><span>{advertiser ? '审核通过后接收平台推送的凭证并自动同步商品' : '审核通过后接收平台凭证，允许平台读取本站预留广告位置，并为已绑定位置请求广告'}</span></li>
            <li><strong>{advertiser ? '上报商品浏览行为' : '上报曝光与点击'}</strong><span>用于广告效果统计和收益结算</span></li></ul>
        </div>
        {info.signedIn && <div className="publisher-authorization-identity">
          {info.isAdministrator ? <><span className="publisher-authorization-avatar" aria-hidden="true">{info.administrator.slice(0,1).toUpperCase()}</span><span>当前管理员 <strong>{info.administrator}</strong></span></>
            : '当前账号无管理员权限，请切换账号。'}
          {info.isAdministrator && <button type="button" disabled={busy} onClick={switchAccount}>切换账号</button>}
        </div>}
      </>}
      {error && <p className="publisher-authorization-error" role="alert">{error}</p>}
      {info && <div className="publisher-authorization-actions">
        {info.isAdministrator ? <button className="publisher-authorization-cancel" disabled={busy} onClick={() => decide(false)}>取消</button>
          : <a className="publisher-authorization-cancel" href={info.cancelUrl}>取消</a>}
        {info.isAdministrator ? <button className="publisher-authorization-approve" disabled={busy} onClick={() => decide(true)}>{busy ? '正在处理…' : '同意授权并继续'}</button>
          : info.signedIn ? <button className="publisher-authorization-approve" disabled={busy} onClick={switchAccount}>切换管理员账号</button>
            : <Link className="publisher-authorization-approve" to="/login" state={{ from: returnTo }}>管理员登录并继续</Link>}
      </div>}
    </div>
    </div>
  </main>;
}
