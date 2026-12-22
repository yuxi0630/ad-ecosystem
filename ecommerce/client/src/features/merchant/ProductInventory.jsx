const money = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });
const pageSize = 8;

export default function ProductInventory({
  products, categories, filters, page, setPage, productsWithAds, canCreateAds,
  checkingAd, changing, onCreateAd, onChangeStatus, openDialog,
}) {
  const { query, category, status, setQuery, setCategory, setStatus } = filters;
  const catalog = products.data ?? [];
  const search = query.trim().toLowerCase();
  const matches = catalog.filter(product =>
    product.name.toLowerCase().includes(search) &&
    (!status || product.status === status) && (!category || product.category === category));
  const lastPage = Math.max(1, Math.ceil(matches.length / pageSize));
  const currentPage = Math.min(page, lastPage);
  const offset = (currentPage - 1) * pageSize;

  return <section className="ops-card ops-inventory" aria-label="商品列表">
    <div className="ops-filters">
      <label className="ops-search"><span className="ops-search-icon" aria-hidden="true" />
        <input aria-label="搜索商品" placeholder="按商品名称搜索" value={query} type="search"
          onChange={event => { setQuery(event.target.value); setPage(1); }} />
      </label>
      <select aria-label="商品分类" value={category} onChange={event => { setCategory(event.target.value); setPage(1); }}>
        <option value="">全部分类</option>
        {categories?.map(name => <option key={name}>{name}</option>)}
      </select>
      <select aria-label="商品状态" value={status} onChange={event => { setStatus(event.target.value); setPage(1); }}>
        <option value="">全部状态</option><option value="ON_SHELF">已上架</option><option value="OFF_SHELF">已下架</option>
      </select>
    </div>
    {matches.length > 0 ? <>
      <table className="ops-table ops-products">
        <thead><tr><th scope="col">商品</th><th scope="col">分类</th><th scope="col">售价</th><th scope="col">状态</th><th scope="col">操作</th></tr></thead>
        <tbody>{matches.slice(offset, offset + pageSize).map(product => {
          const active = product.status === 'ON_SHELF';
          return <tr key={product.id}>
            <td><div className="ops-product">
              <img key={product.imageUrl} src={product.imageUrl} alt="" width="48" height="48" loading="lazy"
                onError={event => { event.currentTarget.style.visibility = 'hidden'; }} />
              <div><strong>{product.name}</strong><small>商品 #{product.id}</small></div>
            </div></td>
            <td className="ops-cell-category">{product.category}</td>
            <td className="ops-price">{money.format(product.price)}</td>
            <td><span className="ops-status" data-state={product.status}>{active ? '已上架' : '已下架'}</span></td>
            <td><div className="ops-actions">
              <button type="button" onClick={() => openDialog('product', product)}>编辑</button>
              <button type="button" disabled={changing !== null} onClick={() => onChangeStatus(product)}>{active ? '下架' : '上架'}</button>
              {productsWithAds.has(product.id) ? <span className="ops-ad-present">已创建广告</span> : canCreateAds && (
                <button type="button" disabled={!active || checkingAd} onClick={() => onCreateAd(product)}>创建广告</button>
              )}
              <button className="ops-delete" type="button" onClick={() => openDialog('delete', product)}>删除</button>
            </div></td>
          </tr>;
        })}</tbody>
      </table>
      <div className="ops-page">
        <span>第 {offset + 1}–{Math.min(offset + pageSize, matches.length)} 项，共 {matches.length} 件</span>
        <div aria-label="商品分页">
          <button type="button" disabled={currentPage === 1} onClick={() => setPage(currentPage - 1)}>上一页</button>
          <span>{currentPage} / {lastPage}</span>
          <button type="button" disabled={currentPage === lastPage} onClick={() => setPage(currentPage + 1)}>下一页</button>
        </div>
      </div>
    </> : <p className="ops-empty">{products.data
      ? catalog.length ? '没有符合筛选条件的商品。' : '暂未添加商品。'
      : products.error ? '商品列表暂时无法加载。' : '正在加载商品…'}</p>}
  </section>;
}
