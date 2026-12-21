import { useEffect, useRef, useState } from 'react';

export function MerchantDialog({ mode, product, categories, tags, resource, close, complete }) {
  const element = useRef(null);
  const [saving, setSaving] = useState(false);
  const [attempted, setAttempted] = useState(false);
  const [requestId] = useState(() => mode === 'ad' ? crypto.randomUUID() : null);
  const [selectedTags, setSelectedTags] = useState(product?.tags ?? []);
  const isAd = mode === 'ad';
  const deleting = mode === 'delete';
  const title = isAd ? '创建推广广告' : deleting ? '删除商品' : product ? '编辑商品' : '新增商品';

  useEffect(() => {
    const dialog = element.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  async function submit(event) {
    event.preventDefault();
    const fields = Object.fromEntries(new FormData(event.currentTarget));
    setSaving(true);
    setAttempted(true);
    try {
      if (deleting) {
        if (await resource.act(product, 'DELETE')) complete('商品已删除');
      } else if (isAd) {
        if (await resource.act({ ...fields, requestId, productId: product.id })) complete('广告已提交审核');
      } else if (await resource.act({ id: product?.id, ...fields, tags: selectedTags })) {
        complete('商品已保存');
      }
    } finally {
      setSaving(false);
    }
  }

  return <dialog className="ops-dialog" ref={element} aria-labelledby="ops-dialog-title"
    onCancel={event => { event.preventDefault(); if (!saving) close(); }}>
    <form onSubmit={submit}>
      <div className="ops-dialog-heading">
        <div><h2 id="ops-dialog-title">{title}</h2>{isAd && <p>推广商品 · {product.name}</p>}</div>
        <button className="ops-close" type="button" aria-label="关闭" onClick={close} disabled={saving}>×</button>
      </div>
      <div className="ops-dialog-body">
        {deleting ? <p>确定删除「{product.name}」？删除后商品将从商城和运营列表中移除。</p> : <>
          <label>{isAd ? '广告标题' : '商品名称'}<input required name={isAd ? 'title' : 'name'}
            defaultValue={product?.name} maxLength={160} /></label>
          {isAd ? <>
            <label>广告文案<textarea rows={3} required name="description" maxLength={6000} defaultValue={product.description} /></label>
            <label>素材地址<input required name="imageUrl" defaultValue={product.imageUrl} maxLength={1000} /></label>
            <div className="ops-field-grid ops-billing">
              <label>计费方式<select name="billingType" defaultValue="CPC"><option value="CPC">CPC · 按点击</option>
                <option value="CPM">CPM · 按千次曝光</option></select></label>
              <label>预算（元）<input required type="number" name="totalBudget" min="0.01" step="0.01" defaultValue="1000" /></label>
              <label>单价（元）<input required type="number" name="unitPrice" min="0.0001" step="0.0001" defaultValue="1" /></label>
            </div>
          </> : <>
            <div className="ops-field-grid">
              <label>售价（元）<input required type="number" name="price" min="0" step="0.01" defaultValue={product?.price ?? 0} /></label>
              <label>分类<select required name="category" defaultValue={product?.category || ''}>
                <option value="" disabled>选择分类</option>
                {categories.data?.map(name => <option key={name}>{name}</option>)}
              </select></label>
            </div>
            <label>商品描述<textarea rows={3} required name="description" maxLength={6000} defaultValue={product?.description} /></label>
            <div className="ops-field-grid">
              <label>图片地址<input required name="imageUrl" defaultValue={product?.imageUrl || '/visuals/product.svg'} maxLength={1000} /></label>
              <label>商品状态<select name="status" defaultValue={product?.status || 'ON_SHELF'}>
                <option value="ON_SHELF">已上架</option><option value="OFF_SHELF">已下架</option>
              </select></label>
            </div>
            <fieldset className="ops-tag-picker">
              <legend>商品标签 <span>{selectedTags.length} / 30</span></legend>
              <div className="ops-tag-options">
                {tags.data?.map(tag => {
                  const selected = selectedTags.includes(tag);
                  return <label key={tag}><input type="checkbox" checked={selected}
                    disabled={!selected && selectedTags.length >= 30} onChange={() => setSelectedTags(current =>
                      selected ? current.filter(item => item !== tag) : [...current, tag])} /><span>{tag}</span></label>;
                })}
              </div>
            </fieldset>
            {(categories.error || tags.error) && <p className="ops-feedback" role="alert">{categories.error || tags.error}</p>}
          </>}
        </>}
        {attempted && resource.error && <p className="ops-feedback" role="alert">{resource.error}</p>}
      </div>
      <div className="ops-dialog-footer">
        <button className="ops-neutral" type="button" onClick={close} disabled={saving}>取消</button>
        <button className={deleting ? 'ops-danger' : 'ops-primary'} type="submit" disabled={saving}>
          {saving ? '处理中…' : deleting ? '确认删除' : isAd ? '提交审核' : '保存商品'}
        </button>
      </div>
    </form>
  </dialog>;
}
