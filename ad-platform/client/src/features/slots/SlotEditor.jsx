import './slots.css';
import { useEffect, useState } from 'react';
import { BusinessDialog } from '../../components/BusinessDialog.jsx';
import { request } from '../../api/request.js';

export default function SlotEditor({ slot, rows, error, save, close }) {
  const [draft, setDraft] = useState({ ...slot, status: slot.id ? slot.status : 'ACTIVE', positionCode: slot.positionCode || slot.code || '' });
  const [positions, setPositions] = useState([]);
  const [loadError, setLoadError] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    let active = true;
    request('/ad-positions').then(value => { if (active) { setPositions(value); setLoadError(''); } })
      .catch(failure => { if (active) setLoadError(failure.message); });
    return () => { active = false; };
  }, []);
  const position = positions.find(item => item.positionCode === draft.positionCode);
  const occupied = new Set(rows.filter(row => row.id !== slot.id)
    .map(row => row.positionCode || row.code));
  const change = key => event => setDraft(previous => ({ ...previous, [key]: event.target.value }));
  async function submit(event) {
    event.preventDefault();
    if (busy || !position || occupied.has(position.positionCode) || (draft.status === 'ACTIVE' && position.status === 'DISABLED')) return;
    setBusy(true);
    try { await save({ ...draft, title: draft.title.trim() }); } finally { setBusy(false); }
  }
  return <BusinessDialog className="slot-editor-dialog" label="广告位设置" title={(slot.id ? '编辑' : '新建') + '广告位'} close={close}>
    <form className="slot-editor" onSubmit={submit}>
      <label className="slot-editor-wide">广告位名称<input required maxLength={100} placeholder="例如：首页顶部横幅" value={draft.title} onChange={change('title')} /></label>
      {!slot.id && <><label className="slot-editor-wide">展示位置<select required value={draft.positionCode} disabled={!positions.length} onChange={change('positionCode')}>
        <option value="">{positions.length ? '请选择媒体预留位置' : loadError ? '位置读取失败' : '暂无可选位置，请先在媒体后台配置'}</option>
        {positions.map(item => <option key={item.positionCode} value={item.positionCode} disabled={occupied.has(item.positionCode) || (item.status === 'DISABLED' && item.positionCode !== draft.positionCode)}>
          {item.name}{occupied.has(item.positionCode) ? '（已绑定）' : item.status === 'DISABLED' ? '（媒体已停用）' : ''}
        </option>)}
      </select></label>
      <label>广告形式<input readOnly value={position?.format || slot.format || '—'} /></label>
      <label>预设尺寸<input readOnly value={(position?.size || slot.size) ? (position?.size || slot.size) + ' px' : '—'} /></label></>}
      {(error || loadError) && <p className="error" role="alert">{error || loadError}</p>}
      <div className="actions slot-editor-actions"><button type="button" className="secondary" disabled={busy} onClick={close}>取消</button><button disabled={busy || !position || occupied.has(draft.positionCode) || (draft.status === 'ACTIVE' && position?.status === 'DISABLED')}>{busy ? '正在保存…' : '保存'}</button></div>
    </form>
  </BusinessDialog>;
}
