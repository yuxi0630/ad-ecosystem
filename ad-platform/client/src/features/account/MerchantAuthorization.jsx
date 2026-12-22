import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { request } from '../../api/request.js';
import { useAuth } from '../../hooks/useAuth.js';
import AuthPage from './AuthPage.jsx';

const token = /^[A-Za-z0-9_-]{43}$/;

export default function MerchantAuthorization() {
  const [params] = useSearchParams();
  const { user, loading } = useAuth();
  const callback = params.get('callback');
  const state = params.get('state');
  const challenge = params.get('challenge');
  const media = callback?.endsWith('/api/ad-platform/callback');
  const expectedRole = media ? 'PUBLISHER' : 'ADVERTISER';
  const valid = Boolean(callback && callback.length <= 600 &&
    (media || callback.endsWith('/api/merchant/ad-platform/callback')) &&
    token.test(state ?? '') && token.test(challenge ?? ''));
  const [site, setSite] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (user?.role !== expectedRole || !valid) return;
    let active = true;
    request('/merchant-connection?' + new URLSearchParams({ callback }))
      .then(value => { if (active) setSite({ ...value, username: user.username, callback }); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [user, valid, callback, expectedRole]);

  async function approve() {
    setBusy(true);
    setError('');
    try {
      const { callbackUrl } = await request('/merchant-connection', {
        method: 'POST', body: { callback, state, challenge },
      });
      window.location.replace(callbackUrl);
    } catch (failure) {
      setError(failure.message);
      setBusy(false);
    }
  }

  if (valid && !loading && !user) return <AuthPage connecting />;
  const approvedSite = valid && site && site.username === user?.username && site.callback === callback ? site : null;
  return (
    <main className="auth-page">
      <section className="auth-panel merchant-authorization" aria-labelledby="merchant-authorization-title">
        <h1 id="merchant-authorization-title">{media ? '授权媒体接入' : '授权商城接入'}</h1>
        {loading ? <p>正在检查登录状态…</p> : !valid ? <p role="alert">连接请求无效，请从网站重新发起。</p> : <>
          {user && <p className="merchant-authorization-account"><span>当前账号</span><strong>{user.username}</strong></p>}
          {user?.role !== expectedRole && <p>{media ? '请使用该网站在广告平台登记的媒体账号。' : '请使用该商城在广告平台登记的投放商账号。'}</p>}
          {approvedSite && <>
            <div className="merchant-authorization-site">
              <h2>{approvedSite.websiteName}</h2>
              <p>{approvedSite.websiteUrl}</p>
            </div>
            <div className="merchant-authorization-scope">
              <h2>授权范围</h2>
              {media ? <ul>
                <li>请求本网站广告位的广告</li>
                <li>上报广告曝光和点击</li>
              </ul> : <ul>
                <li>同步商城商品</li>
                <li>提交商品广告并查询审核结果</li>
                <li>上报商品浏览行为</li>
              </ul>}
            </div>
          </>}
          {user?.role === expectedRole && !approvedSite && !error && <p>正在核对网站信息…</p>}
          {error && <p className="auth-notice auth-error" role="alert">{error}</p>}
          {approvedSite && <div className="merchant-authorization-actions">
            <a href={new URL(media ? '/ad-platform' : '/merchant', approvedSite.websiteUrl).href}>{media ? '返回媒体站' : '返回商城'}</a>
            <button className="auth-submit" type="button" disabled={busy} onClick={approve}>
              {busy ? '正在连接…' : '授权并连接'}
            </button>
          </div>}
        </>}
      </section>
    </main>
  );
}
