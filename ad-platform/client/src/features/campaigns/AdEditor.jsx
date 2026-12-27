import { useEffect, useId, useRef, useState } from 'react';
import DateField from '../../components/DateField.jsx';
import { dateInputValue } from '../../utils.js';
import './advertiser-products.css';

export default function AdEditor({ ad, products = [], error, save, close }) {
  const [draft, setDraft] = useState(ad);
  const [saving, setSaving] = useState(false);
  const [attempted, setAttempted] = useState(false);
  const element = useRef(null);
  const titleId = useId();
  const creating = !ad.id;
  const product = products.find(item => item.productId === draft.productId);
  const change = key => event => setDraft(previous => ({ ...previous, [key]: event.target.value }));

  useEffect(() => {
    const dialog = element.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  return <dialog className="ad-editor-dialog" ref={element} aria-labelledby={titleId}
    onCancel={event => { event.preventDefault(); if (!saving) close(); }}>
    <form onSubmit={async event => {
      event.preventDefault();
      if (saving) return;
      setAttempted(true);
      setSaving(true);
      try { await save(draft); } finally { setSaving(false); }
    }}>
      <div className="ad-editor-heading dialog-heading">
        <h2 id={titleId}>{creating ? '创建广告' : '编辑广告'}</h2>
        <button className="dialog-dismiss" type="button" aria-label="关闭" disabled={saving} onClick={close}>×</button>
      </div>
      <div className="ad-editor-body">
      {creating ? <p className="ad-editor-product">推广商品：<strong>{product?.name || '商品'}</strong><span>#{draft.productId}</span></p>
        : <label>商品标识<input readOnly value={draft.productId} /></label>}
      <label>广告标题<input required maxLength={160} value={draft.title} onChange={change('title')} /></label>
      <label>广告文案<textarea rows={3} required maxLength={6000} value={draft.description} onChange={change('description')} /></label>
      <label>素材地址<input required type="url" maxLength={1000} value={draft.imageUrl} onChange={change('imageUrl')} /></label>
      <div className="ad-editor-fields ad-editor-billing">
        <label>计费方式<select value={draft.billingType} onChange={change('billingType')}>
          <option value="CPC">CPC · 按点击</option><option value="CPM">CPM · 按千次曝光</option>
        </select></label>
        <label>预算（元）<input required type="number" min="0.01" step="0.01" value={draft.totalBudget} onChange={change('totalBudget')} /></label>
        <label>单价（元）<input required type="number" min="0.0001" step="0.0001" value={draft.unitPrice} onChange={change('unitPrice')} /></label>
      </div>
      <div className="ad-editor-fields">
        <label>投放开始日期<DateField required value={dateInputValue(draft.startTime)} onChange={change('startTime')} /></label>
        <label>投放结束日期<DateField required value={dateInputValue(draft.endTime)} onChange={change('endTime')} /></label>
      </div>
      {attempted && error && <p className="error" role="alert">{error}</p>}
      </div>
      <div className="ad-editor-footer">
        <button type="button" disabled={saving} className="secondary" onClick={close}>取消</button>
        <button disabled={saving}>{saving ? '正在提交…' : '确认'}</button>
      </div>
    </form>
  </dialog>;
}
