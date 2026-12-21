import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { useResource } from '../../hooks/useResource.js';
import { MerchantDialog } from './MerchantDialog.jsx';
import './merchant.css';

const sections = [
  ['products', '商品管理'],
  ['taxonomy', '分类与标签'],
  ['ads', '广告提交记录'],
];
const pageSize = 8;
const auditLabels = { DRAFT: '草稿', PENDING: '待审核', APPROVED: '审核通过', REJECTED: '已驳回' };
const money = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' });

function TaxonomyCard({ resource, title, description }) {
  const [saving, setSaving] = useState(false);

  async function add(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const name = new FormData(form).get('name').trim();
    if (!name) return;
    setSaving(true);
    try {
      if (await resource.act({ name })) form.reset();
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="ops-card ops-taxonomy">
      <div><h2>{title}</h2><p>{description}</p></div>
      <form onSubmit={add}>
        <input name="name" aria-label={'新增' + title} placeholder={'输入' + title + '名称'} required maxLength={60} />
        <button className="ops-primary" disabled={saving} type="submit">{saving ? '添加中…' : '添加'}</button>
      </form>
      {resource.error && <p className="ops-feedback" role="alert">{resource.error}</p>}
      <div className="ops-chips" aria-label={title}>
        {resource.data?.map(name => <span key={name}>{name}</span>)}
        {resource.data?.length === 0 && <p>暂无{title}</p>}
      </div>
    </section>
  );
}

export default function Merchant() {
  const { user } = useShopSession();
  const products = useResource('merchant/products');
  const categories = useResource('categories');
  const tags = useResource('tags');
  const submissions = useResource('submissions');
  const [section, setSection] = useState('products');
  const [dialog, setDialog] = useState(null);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(1);
  const [notice, setNotice] = useState('');
  const [changing, setChanging] = useState(null);
  const catalog = products.data ?? [];
  const ads = submissions.data ?? [];
  const matches = catalog.filter(product =>
    product.name.toLowerCase().includes(query.trim().toLowerCase()) &&
    (!status || product.status === status) && (!category || product.category === category));
  const lastPage = Math.max(1, Math.ceil(matches.length / pageSize));
  const currentPage = Math.min(page, lastPage);
  const offset = (currentPage - 1) * pageSize;

  function openDialog(mode, product) {
    setNotice('');
    setDialog({ mode, product });
  }

  async function changeStatus(product) {
    setChanging(product.id);
    setNotice('');
    try {
      const isOnShelf = product.status === 'ON_SHELF';
      if (await products.act({ ...product, status: isOnShelf ? 'OFF_SHELF' : 'ON_SHELF' })) {
        setNotice(isOnShelf ? '商品已下架' : '商品已上架');
      }
    } finally {
      setChanging(null);
    }
  }

  return (
    <div className="ops">
      <aside className="ops-sidebar">
        <Link className="ops-brand" to="/merchant" onClick={() => setSection('products')}>
          <span className="ops-brand-mark" aria-hidden="true">栖</span><span>栖物优选</span>
        </Link>
        <nav className="ops-nav" aria-label="运营后台导航">
          {sections.map(([id, label]) => (
            <button key={id} type="button" aria-current={id === section ? 'page' : undefined} onClick={() => {
              setSection(id);
              setNotice('');
            }}>{label}</button>
          ))}
        </nav>
        <Link className="ops-back" to="/"><span aria-hidden="true">←</span> 返回商城</Link>
      </aside>

      <main className="ops-main">
        <div className="ops-top">
          <span>商城运营后台</span>
          <Link className="ops-account" to="/account"><b aria-hidden="true">{user.nickname?.[0] || '栖'}</b>{user.nickname || user.username}</Link>
        </div>
        <div className="ops-content">
          <div className="ops-heading">
            <h1>{sections.find(([id]) => id === section)[1]}</h1>
            {section === 'products' && <button className="ops-primary" type="button" onClick={() => openDialog('product')}>
              <span aria-hidden="true">＋</span> 新增商品
            </button>}
          </div>
          {notice && <p className="ops-feedback" role="status">{notice}</p>}

          {section === 'products' && <>
            {products.error && <p className="ops-feedback" role="alert">{products.error}</p>}
            <section className="ops-card ops-inventory" aria-label="商品列表">
              <div className="ops-filters">
                <label className="ops-search"><span className="ops-search-icon" aria-hidden="true" />
                  <input aria-label="搜索商品" placeholder="按商品名称搜索" value={query} type="search"
                    onChange={event => { setQuery(event.target.value); setPage(1); }} />
                </label>
                <select aria-label="商品分类" value={category} onChange={event => { setCategory(event.target.value); setPage(1); }}>
                  <option value="">全部分类</option>
                  {categories.data?.map(name => <option key={name}>{name}</option>)}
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
                        <button type="button" disabled={changing !== null} onClick={() => changeStatus(product)}>{active ? '下架' : '上架'}</button>
                        <button type="button" disabled={!active} onClick={() => openDialog('ad', product)}>创建广告</button>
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
            </section>
          </>}

          {section === 'taxonomy' && <div className="ops-taxonomies">
            <TaxonomyCard resource={categories} title="商品分类" description="用于商城导航和后台筛选。" />
            <TaxonomyCard resource={tags} title="商品标签" description="用于描述商品特征和匹配相关广告。" />
          </div>}

          {section === 'ads' && <>
            {submissions.error && <p className="ops-feedback" role="alert">{submissions.error}</p>}
            <section className="ops-card" aria-label="广告提交记录">
              {ads.length > 0 ? <div className="ops-table-scroll"><table className="ops-table ops-ads">
                <thead><tr><th scope="col">广告</th><th scope="col">预算</th><th scope="col">审核状态</th><th scope="col">审核说明</th></tr></thead>
                <tbody>{ads.map(ad => <tr key={ad.id}>
                  <td><strong>{ad.title}</strong><small>广告 #{ad.platformAdId}</small></td>
                  <td className="ops-price">{money.format(ad.totalBudget)}</td>
                  <td><span className="ops-status" data-state={ad.auditStatus}>{auditLabels[ad.auditStatus] || ad.auditStatus}</span></td>
                  <td>{ad.reason || '—'}</td>
                </tr>)}</tbody>
              </table></div> : <p className="ops-empty">{submissions.data ? '暂无提交记录，可为已上架商品创建广告。' :
                submissions.error ? '提交记录暂时无法加载。' : '正在加载提交记录…'}</p>}
            </section>
          </>}
        </div>
      </main>

      {dialog && <MerchantDialog {...dialog} categories={categories} tags={tags}
        resource={dialog.mode === 'ad' ? submissions : products} close={() => setDialog(null)}
        complete={message => {
          if (dialog.mode === 'ad') setSection('ads');
          setNotice(message);
          setDialog(null);
        }} />}
    </div>
  );
}
