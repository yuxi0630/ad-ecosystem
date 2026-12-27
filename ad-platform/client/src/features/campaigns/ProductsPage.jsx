import { useState } from 'react';
import { useAdvertiserProducts } from '../../hooks/useAdvertiserProducts.js';
import { useBusiness } from '../../hooks/useBusiness.js';
import { newAd } from '../../utils.js';
import AdEditor from './AdEditor.jsx';
import './advertiser-products.css';

export default function ProductsPage() {
  const { products, error, loading } = useAdvertiserProducts();
  const ads = useBusiness('ads', 'ADVERTISER');
  const [selected, setSelected] = useState(null);
  const [notice, setNotice] = useState('');
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(1);
  const categories = [...new Set(products.map(product => product.category).filter(Boolean))]
    .sort((a, b) => a.localeCompare(b, 'zh-CN'));
  const rows = products.filter(product =>
    [product.name, product.productId, product.category].join(' ').toLowerCase().includes(query.trim().toLowerCase())
    && (!category || product.category === category)
    && (!status || (status === 'on' ? product.promotable : !product.promotable)));
  const pages = Math.max(1, Math.ceil(rows.length / 12));
  const current = Math.min(page, pages);
  const advertised = new Set(ads.rows.filter(ad => ['DRAFT', 'PENDING', 'APPROVED'].includes(ad.auditStatus)).map(ad => ad.productId));

  async function save(draft) {
    if (await ads.act(draft)) {
      setSelected(null);
      setNotice('广告已提交管理员审核，可在投放管理查看审核状态。');
    }
  }

  return <>
    <div className="page-heading"><h1>创建广告</h1></div>
    {error && <p className="error" role="alert">{error}</p>}
    {ads.visibleError && <p className="error" role="alert">{ads.visibleError}</p>}
    {notice && <p className="notice" role="status">{notice}</p>}
    <div className="card filters">
      <label>搜索<input aria-label="搜索商品" placeholder="搜索商品名称、标识或分类" type="search" value={query} onChange={e => { setQuery(e.target.value); setPage(1); }} /></label>
      <label>分类<select aria-label="商品分类" value={category} onChange={e => { setCategory(e.target.value); setPage(1); }}>
        <option value="">全部分类</option>
        {categories.map(name => <option key={name} value={name}>{name}</option>)}
      </select></label>
      <label>商品状态<select aria-label="商品状态" value={status} onChange={e => { setStatus(e.target.value); setPage(1); }}>
        <option value="">全部商品</option><option value="on">已上架</option><option value="off">已下架或删除</option>
      </select></label>
    </div>
    <section className="card" aria-label="选择广告商品" aria-busy={loading}>
      {loading ? <p className="empty">正在加载商品…</p> : rows.length ? <div className="table-wrap"><table className="business-table advertiser-products-table">
        <thead><tr><th>商品 / 标识</th><th>分类</th><th>商品状态</th><th>操作</th></tr></thead>
        <tbody>{rows.slice((current - 1) * 12, current * 12).map(product => <tr key={product.productId}>
          <td><div className="advertiser-product">
            <span className="advertiser-product-image"><span>暂无图片</span>
              {product.imageUrl && <img key={product.imageUrl} src={product.imageUrl} alt="" width="56" height="56" loading="lazy"
                onError={event => { event.currentTarget.hidden = true; }} />}
            </span>
            <div><strong>{product.name || '商品 #' + product.productId}</strong><small>#{product.productId}</small></div>
          </div></td>
          <td>{product.category}</td><td>{product.promotable ? '已上架' : '已下架或删除'}</td>
          <td>{product.promotable ? advertised.has(product.productId) ? '已创建广告' :
            <button disabled={ads.loading} onClick={() => { setNotice(''); setSelected(product); }}>创建广告</button>
            : '暂不可推广'}</td>
        </tr>)}</tbody>
      </table></div> : <p className="empty">{error ? '暂时无法加载商品。' : products.length ? '没有符合条件的商品。' : '暂无已同步商品。请确认商家入驻审核与站点授权已完成，并在商城添加商品，稍后刷新。'}</p>}
      {!loading && rows.length > 0 && <div className="actions business-pagination">
        <span>共 {rows.length} 件商品</span>
        <button className="secondary" disabled={current === 1} onClick={() => setPage(current - 1)}>上一页</button>
        <span>{current} / {pages}</span>
        <button className="secondary" disabled={current === pages} onClick={() => setPage(current + 1)}>下一页</button>
      </div>}
    </section>
    {selected && <AdEditor key={selected.productId} ad={newAd(selected)} products={[selected]} error={ads.visibleError}
      save={save} close={() => setSelected(null)} />}
  </>;
}
