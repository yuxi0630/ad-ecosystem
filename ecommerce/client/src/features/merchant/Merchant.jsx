import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { connectAdPlatform, getData } from '../../api/business.js';
import { useShopSession } from '../../hooks/useShopSession.js';
import { useResource } from '../../hooks/useResource.js';
import { MerchantDialog } from './MerchantDialog.jsx';
import AdSubmissions from './AdSubmissions.jsx';
import TaxonomyCard from './TaxonomyCard.jsx';
import ProductInventory from './ProductInventory.jsx';
import './merchant.css';

const sections = [
  ['products', '商品管理'],
  ['taxonomy', '分类与标签'],
  ['ads', '广告提交记录'],
];

export default function Merchant() {
  const { user } = useShopSession();
  const products = useResource('merchant/products');
  const categories = useResource('categories');
  const tags = useResource('tags');
  const submissions = useResource('submissions');
  const [params, setParams] = useSearchParams();
  const connectionResult = params.get('adConnection');
  const resumeProductId = connectionResult === 'connected' ? params.get('adProduct') : null;
  const [section, setSection] = useState('products');
  const [dialog, setDialog] = useState(null);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(1);
  const [notice, setNotice] = useState('');
  const [changing, setChanging] = useState(null);
  const [checkingAd, setCheckingAd] = useState(false);
  const [adError, setAdError] = useState('');
  const [reconnectProduct, setReconnectProduct] = useState(null);
  const [actingOnAd, setActingOnAd] = useState(false);
  const connectionError = connectionResult === 'invalid' ? '授权已过期，请重新发起。'
    : connectionResult === 'failed' ? '广告平台未能完成授权，请重试。' : '';
  const catalog = products.data ?? [];
  const ads = submissions.data ?? [];
  const productsWithAds = new Set(ads.filter(ad => ad.auditStatus !== 'REJECTED').map(ad => ad.productId));
  const resumeProduct = resumeProductId && catalog.find(product =>
    String(product.id) === resumeProductId && product.status === 'ON_SHELF' && !productsWithAds.has(product.id));
  const activeDialog = dialog ?? (section === 'products' && submissions.data && resumeProduct ? { mode: 'ad', product: resumeProduct } : null);

  function openDialog(mode, product) {
    setNotice('');
    setDialog({ mode, product });
  }

  function closeDialog() {
    setDialog(null);
    if (resumeProductId) {
      const next = new URLSearchParams(params);
      next.delete('adConnection');
      next.delete('adProduct');
      setParams(next, { replace: true });
    }
  }

  async function prepareAd(product) {
    setCheckingAd(true);
    setAdError('');
    setReconnectProduct(null);
    try {
      const connection = await getData('merchant/ad-platform');
      if (!connection.eligible) {
        setAdError('请使用商城运营账号创建广告。');
      } else if (connection.connected) {
        openDialog('ad', product);
      } else if (connection.state === 'RECONNECT_REQUIRED') {
        setAdError('广告平台凭证已失效或授权已撤销，请重新连接。');
        setReconnectProduct(product);
      } else if (connection.state === 'SYNCING') {
        setAdError('入驻审核或凭证同步尚未完成，请稍后重试。');
      } else {
        setAdError('请先在广告平台注册投放商账号，并由商城管理员完成授权。');
      }
    } catch (error) {
      setAdError(error.message);
    } finally {
      setCheckingAd(false);
    }
  }

  async function reconnect() {
    setCheckingAd(true);
    setAdError('');
    try { await connectAdPlatform(reconnectProduct.id); }
    catch (error) { setAdError(error.message); }
    finally { setCheckingAd(false); }
  }

  async function withdrawAd(ad) {
    setActingOnAd(true);
    setAdError('');
    setNotice('');
    try {
      if (await submissions.act({ id: ad.id }, 'POST')) setNotice('广告已撤回');
    } finally {
      setActingOnAd(false);
    }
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
          {(adError || connectionError) && <p className="ops-feedback" role="alert">{adError || connectionError}</p>}

          {reconnectProduct && <button type="button" className="ops-primary" disabled={checkingAd} onClick={reconnect}>
            {checkingAd ? '正在连接…' : '重新连接广告平台'}
          </button>}

          {section === 'products' && <>
            {products.error && <p className="ops-feedback" role="alert">{products.error}</p>}
            {resumeProductId && products.data && !resumeProduct && (
              <p className="ops-feedback" role="status">广告平台已连接，原商品当前无法再创建广告。</p>
            )}
            <ProductInventory products={products} categories={categories.data}
              filters={{ query, category, status, setQuery, setCategory, setStatus }} page={page} setPage={setPage}
              productsWithAds={productsWithAds} canCreateAds={Boolean(submissions.data)}
              checkingAd={checkingAd} changing={changing} onCreateAd={prepareAd}
              onChangeStatus={changeStatus} openDialog={openDialog} />
          </>}

          {section === 'taxonomy' && <div className="ops-taxonomies">
            <TaxonomyCard resource={categories} title="商品分类" />
            <TaxonomyCard resource={tags} title="商品标签" />
          </div>}

          {section === 'ads' && <AdSubmissions resource={submissions} withdrawing={actingOnAd} onWithdraw={withdrawAd} />}
        </div>
      </main>

      {activeDialog && <MerchantDialog {...activeDialog} categories={categories} tags={tags}
        resource={activeDialog.mode === 'ad' ? submissions : products} close={closeDialog}
        complete={message => {
          if (activeDialog.mode === 'ad') setSection('ads');
          setNotice(message);
          closeDialog();
        }} />}
    </div>
  );
}
