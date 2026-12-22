import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import './media-ad-connection.css';

const messages = new Map([
  ['connected', '广告平台已连接。'],
  ['invalid', '授权请求已过期，请重新连接。'],
  ['failed', '无法完成授权，请重新连接。'],
]);

export default function MediaAdConnection({ request }) {
  const [params] = useSearchParams();
  const result = params.get('adConnection');
  const [connection, setConnection] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    let active = true;
    request('/ad-platform')
      .then(value => { if (active) setConnection(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request]);

  async function connect() {
    setBusy(true);
    setError('');
    try {
      const { authorizationUrl } = await request('/ad-platform', { method: 'POST' });
      window.location.assign(authorizationUrl);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="media-ad-connection">
      <h1>连接广告平台</h1>
      {connection && <p>{connection.connected ? '已连接' : '请用本站的广告位提供者账号授权。'}</p>}
      {!connection && !error && <p>正在查询连接状态…</p>}
      {(error || messages.has(result)) && <p role={error || result !== 'connected' ? 'alert' : 'status'}>
        {error || messages.get(result)}
      </p>}
      <div className="media-ad-connection-actions">
        <Link to="/">返回首页</Link>
        <button type="button" disabled={busy} onClick={connect}>
          {busy ? '正在跳转…' : connection?.connected ? '重新授权' : '连接广告平台'}
        </button>
      </div>
    </section>
  );
}
