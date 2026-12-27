import { useState } from 'react';
import { useResource } from '../../hooks/useResource.js';
import { request } from '../../api/request.js';
import { Link, useSearchParams } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import '../../../../../shared/ui/publisher-authorization.css';

export default function PlatformConnection() {
  const { user, loading: sessionLoading } = useShopSession();
  return <main className="publisher-authorization" aria-labelledby="product-authorization-title">
    <div className="publisher-authorization-layout"><section className="publisher-authorization-card">
      <h1 id="product-authorization-title">授权同步商品</h1>
      <p className="publisher-authorization-intro">允许广告平台同步本站商品</p>
      <dl className="publisher-authorization-details">
        <div><dt>授权网站</dt><dd>栖物优选<small>{window.location.origin}</small></dd></div>
      </dl>
      <div className="publisher-authorization-scope"><h2>本次授权内容</h2>
        <ul><li><strong>同步商城商品</strong><span>同步商品资料与上下架状态，用于创建广告</span></li></ul>
      </div>
      {sessionLoading ? <p role="status">正在检查商城账号…</p> : !user ?
        <div className="publisher-authorization-actions">
          <Link className="publisher-authorization-cancel" to="/">取消</Link>
          <Link className="publisher-authorization-approve" to="/login" state={{ from: '/sync-products' }}>管理员登录并继续</Link>
        </div> : <ConnectionDetails user={user} />}
    </section></div>
  </main>;
}

function ConnectionDetails({ user }) {
  const [params] = useSearchParams();
  const { data, error } = useResource('merchant/ad-platform');
  const loading = !data && !error;
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState('');

  async function switchAccount() {
    setBusy(true);
    try {
      await request('/logout', { method: 'POST' });
      window.location.assign('/login?returnTo=' + encodeURIComponent('/sync-products'));
    } catch (exception) { setFailure(exception.message); setBusy(false); }
  }

  async function connect() {
    if (busy) return;
    setBusy(true);
    setFailure('');
    try {
      const { authorizationUrl } = await request('/merchant/ad-platform', { method: 'POST' });
      window.location.assign(authorizationUrl);
    } catch (exception) {
      setFailure(exception.message);
      setBusy(false);
    }
  }

  return <>
    <div className="publisher-authorization-identity">
      <span className="publisher-authorization-avatar" aria-hidden="true">{user.username.slice(0, 1).toUpperCase()}</span>
      <span>当前账号 <strong>{user.username}</strong></span>
      <button type="button" disabled={busy} onClick={switchAccount}>切换账号</button>
    </div>
    {loading && <p role="status">正在检查连接…</p>}
    {data && !data.eligible && <p className="publisher-authorization-error" role="alert">请使用商城运营账号授权连接。</p>}
    {(failure || error) && <p className="publisher-authorization-error" role="alert">{failure || error}</p>}
    {['failed', 'invalid'].includes(params.get('adConnection')) && <p className="publisher-authorization-error" role="alert">授权未完成，请重新连接。</p>}
    <div className="publisher-authorization-actions">
      <Link className="publisher-authorization-cancel" to="/">取消</Link>
      {data?.eligible ? data.connected
        ? <a className="publisher-authorization-approve" href={data.platformProductsUrl}>返回广告平台查看商品</a>
        : <button type="button" className="publisher-authorization-approve" disabled={busy} onClick={connect}>
      {busy ? '正在前往授权…' : data.connected ? '重新授权' : '授权并连接'}
    </button> : data && <button type="button" className="publisher-authorization-approve" disabled={busy} onClick={switchAccount}>切换管理员账号</button>}
    </div>
  </>;
}
