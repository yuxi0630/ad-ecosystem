import { useEffect, useState } from 'react';
import { BusinessDialog } from './BusinessList.jsx';
import { request } from '../../api/request.js';

export default function SlotEditor({ slot, rows, admin, error, save, close }) {
  const [draft, setDraft] = useState({ ...slot, status: slot.id ? slot.status : 'ACTIVE', positionCode: slot.positionCode || slot.code || '' });
  const [positions, setPositions] = useState([]);
  const [loadError, setLoadError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    let active = true;
    const query = admin && draft.siteId ? '?' + new URLSearchParams({ siteId: draft.siteId }) : '';
    request('/ad-positions' + query).then(value => { if (active) { setPositions(value); setLoadError(''); } })
      .catch(failure => { if (active) setLoadError(failure.message); });
    return () => { active = false; };
  }, [admin, draft.siteId]);
  const position = positions.find(item => item.positionCode === draft.positionCode);
  const occupied = new Set(rows.filter(row => row.id !== slot.id && (!admin || row.siteId === draft.siteId))
    .map(row => row.positionCode || row.code));
  const change = key => event => setDraft(previous => ({ ...previous, [key]: event.target.value }));
  async function submit(event) {
    event.preventDefault();
    if (busy || !position || occupied.has(position.positionCode)) return;
    setBusy(true);
    try { await save({ ...draft, title: draft.title.trim() }); } finally { setBusy(false); }
  }
  return <BusinessDialog label="广告位设置" title={(slot.id ? '编辑' : '新建') + '广告位'} close={close}>
    <form className="slot-editor" onSubmit={submit}>
      <label className="slot-editor-wide">广告位名称<input required maxLength={100} placeholder="例如：首页顶部横幅" value={draft.title} onChange={change('title')} /></label>
      {admin && <label className="slot-editor-wide">媒体站点 ID<input required value={draft.siteId} onChange={change('siteId')} /></label>}
      <label className="slot-editor-wide">展示位置<select required value={draft.positionCode} disabled={Boolean(slot.id) || !positions.length} onChange={change('positionCode')}>
        <option value="">{positions.length ? '请选择预设展示位置' : '正在加载展示位置…'}</option>
        {positions.map(item => <option key={item.positionCode} value={item.positionCode} disabled={occupied.has(item.positionCode)}>
          {item.name}{occupied.has(item.positionCode) ? '（已绑定）' : ''}
        </option>)}
      </select></label>
      <dl className="slot-position-specs slot-editor-wide">
        <div><dt>广告形式</dt><dd>{position?.format || '—'}</dd></div>
        <div><dt>广告尺寸</dt><dd>{position ? position.size + ' px' : '—'}</dd></div>
      </dl>
      {(error || loadError) && <p className="error" role="alert">{error || loadError}</p>}
      <div className="actions slot-editor-actions"><button disabled={busy || !position || occupied.has(draft.positionCode)}>{busy ? '正在保存…' : '保存'}</button><button type="button" className="secondary" onClick={close}>取消</button></div>
    </form>
  </BusinessDialog>;
}
