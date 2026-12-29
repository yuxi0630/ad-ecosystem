import { useEffect, useRef, useState } from 'react';

/** Owns only reserved-position loading, filtering and availability changes. */
export default function MediaPositionInventory({ request }) {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [changingCode, setChangingCode] = useState(null);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const changing = useRef(false);
  useEffect(() => {
    let active = true;
    request('/ad-positions').then(value => { if (active) setData(value); })
      .catch(failure => { if (active) setError(failure.message); });
    return () => { active = false; };
  }, [request]);
  const mounts = data?.mounts || [];
  const positions = data?.positions || [];
  async function changeAvailability(position) {
    if (changing.current) return;
    changing.current = true; setChangingCode(position.positionCode);
    setBusy(true); setError('');
    const nextStatus = position.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
    try {
      await request('/ad-positions/' + position.positionCode, { method: 'PUT', body: {
        name: position.name, mountPoint: position.mountPoint, format: position.format, status: nextStatus,
      } });
      setData(current => ({ ...current, positions: current.positions.map(item => item.positionCode === position.positionCode ? { ...item, status: nextStatus } : item) }));
    } catch (failure) { setError(failure.message); }
    finally { changing.current = false; setChangingCode(null); setBusy(false); }
  }
  const visible = positions.filter(p => (!status || p.status === status) && [p.name, mounts.find(m => m.code === p.mountPoint)?.name].join(' ').toLowerCase().includes(query.trim().toLowerCase()));

  return <>
    {error && <p role="alert" className="media-position-error">{error}</p>}
    <section className="mp-inventory" aria-label="预留广告位置"><div className="mp-toolbar"><label className="mp-search"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><circle cx="10.5" cy="10.5" r="6.5" /><path d="m16 16 4 4" /></svg><input aria-label="搜索位置" placeholder="搜索位置名称" value={query} onChange={e => setQuery(e.target.value)} /></label><select aria-label="筛选位置状态" value={status} onChange={e => setStatus(e.target.value)}><option value="">全部状态</option><option value="ACTIVE">可用</option><option value="DISABLED">不可用</option></select></div>
      <div className="mp-table-scroll"><table><thead><tr><th>位置名称</th><th>页面位置</th><th>广告形式</th><th>预设尺寸</th><th>状态</th><th>操作</th></tr></thead><tbody>{visible.map(p => <tr key={p.positionCode}><td><strong>{p.name}</strong></td><td>{mounts.find(m => m.code === p.mountPoint)?.name || p.mountPoint}</td><td>{p.format}</td><td className="mp-dimensions">{p.size.replace('×', ' × ')}<small>px</small></td><td><span className="mp-status" data-state={p.status}>{p.status === 'ACTIVE' ? '可用' : '不可用'}</span></td><td><button className="mp-edit" disabled={busy} onClick={() => changeAvailability(p)}>{changingCode === p.positionCode ? '处理中…' : p.status === 'ACTIVE' ? '设为不可用' : '设为可用'}</button></td></tr>)}</tbody></table></div>
      {!visible.length && <p className="mp-empty">{!data && !error ? '正在加载位置…' : query || status ? '没有符合条件的位置' : '暂无预留位置'}</p>}
      <footer className="mp-inventory-footer"><span>共 {visible.length} 个位置</span></footer></section>
  </>;
}
