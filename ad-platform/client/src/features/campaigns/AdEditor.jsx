import { useState } from 'react';
import DateField from '../../components/DateField.jsx';
import { dateInputValue } from '../../utils.js';
import { BusinessDialog } from './BusinessList.jsx';

export default function AdEditor({ ad, error, save, close }) {
  const [draft, setDraft] = useState(ad);
  const change = key => event => setDraft(previous => ({ ...previous, [key]: event.target.value }));

  return <BusinessDialog label="编辑业务" title="编辑广告管理" close={close}>
    <form onSubmit={event => {
      event.preventDefault();
      save(draft);
    }}>
      <label>广告标题<input required value={draft.title} onChange={change('title')} /></label>
      <label>广告文案<input required value={draft.description} onChange={change('description')} /></label>
      <label>商品标识<input readOnly value={draft.productId} /></label>
      <label>素材地址<input required value={draft.imageUrl} onChange={change('imageUrl')} /></label>
      <label>计费方式<select value={draft.billingType} onChange={change('billingType')}><option>CPM</option><option>CPC</option></select></label>
      <label>计费单价<input required type="number" min="0.01" step="any" value={draft.unitPrice} onChange={change('unitPrice')} /></label>
      <label>总预算<input required type="number" min="0.01" step="any" value={draft.totalBudget} onChange={change('totalBudget')} /></label>
      <label>开始日期<DateField required value={dateInputValue(draft.startTime)} onChange={change('startTime')} /></label>
      <label>结束日期<DateField required value={dateInputValue(draft.endTime)} onChange={change('endTime')} /></label>
      {error && <p className="error">{error}</p>}
      <div className="actions"><button>保存</button><button type="button" className="secondary" onClick={close}>取消</button></div>
    </form>
  </BusinessDialog>;
}
