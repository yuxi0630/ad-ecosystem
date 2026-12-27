import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useShopSession } from '../../hooks/useShopSession.js';
import { useResource } from '../../hooks/useResource.js';
import { MerchantDialog } from './MerchantDialog.jsx';
import TaxonomyCard from './TaxonomyCard.jsx';
import ProductInventory from './ProductInventory.jsx';
import './merchant.css';

const sections = [
  ['products', '商品管理'],
  ['taxonomy', '分类与标签'],
];

export default function Merchant() {
  const { user } = useShopSession();
  const products = useResource('merchant/products');
  const categories = useResource('categories');
  const tags = useResource('tags');
  const [section, setSection] = useState('products');
  const [dialog, setDialog] = useState(null);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(1);
  const [notice, setNotice] = useState('');
  const [changing, setChanging] = useState(null);

  function openDialog(mode, product) {
    setNotice('');
    setDialog({ mode, product });
  }

  function closeDialog() {
    setDialog(null);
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
            <ProductInventory products={products} categories={categories.data}
              filters={{ query, category, status, setQuery, setCategory, setStatus }} page={page} setPage={setPage}
              changing={changing}
              onChangeStatus={changeStatus} openDialog={openDialog} />
          </>}

          {section === 'taxonomy' && <div className="ops-taxonomies">
            <TaxonomyCard resource={categories} title="商品分类" />
            <TaxonomyCard resource={tags} title="商品标签" />
          </div>}

        </div>
      </main>

      {dialog && <MerchantDialog {...dialog} categories={categories} tags={tags}
        resource={products} close={closeDialog}
        complete={message => {
          setNotice(message);
          closeDialog();
        }} />}
    </div>
  );
}
