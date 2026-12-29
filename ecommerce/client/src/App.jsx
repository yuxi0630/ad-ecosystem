import CookieConsent from '../../../shared/ui/CookieConsent.jsx';
import PublisherAuthorization from '../../../shared/ui/PublisherAuthorization.jsx';
import { request } from './api/request.js';
import { useEffect } from 'react';
import { BrowserRouter, Routes, Route, Link, Navigate, useMatch } from 'react-router-dom';
import ShopProvider from './features/account/ShopProvider.jsx';
import { useShopSession } from './hooks/useShopSession.js';
import Catalog from './features/catalog/Catalog.jsx';
import ShopHeader from './features/catalog/ShopHeader.jsx';
import Account from './features/account/Account.jsx';
import ShopProfile from './features/account/ShopProfile.jsx';
import Merchant from './features/merchant/Merchant.jsx';
import { advertising } from './api/advertising.js';
import './styles.css';
import './storefront.css';
import '../../../shared/ui/field-focus.css';
function Guard({ children, merchant = false }) {
  const { user, loading } = useShopSession();
  if (loading) return <p>加载中…</p>;
  return !user ? <Navigate replace to="/login" />
    : merchant && user.role !== 'MERCHANT' ? <p>仅商城运营者可访问此页面</p> : children;
}
function Site() {
  const { user, loading } = useShopSession();
  const merchantPage = useMatch('/merchant');
  const loginPage = useMatch('/login');
  const authorizationPage = useMatch('/publisher-authorization');
  const syncPage = useMatch('/sync-products');
  if (loading) return <p>加载中…</p>;
  if (syncPage) return <Navigate replace to="/merchant" />;
  if (authorizationPage) return <PublisherAuthorization request={request} advertiser />;
  if (merchantPage) return <Guard merchant><Merchant /></Guard>;
  if (user?.role === 'MERCHANT' && !loginPage) return <Navigate replace to="/merchant" />;
  return <><ShopHeader /><main><Routes>
    <Route path="/" element={<Catalog />} /><Route path="/products" element={<Catalog />} /><Route path="/products/:id" element={<Catalog detail />} />
    <Route path="/login" element={<Account key="login" />} /><Route path="/register" element={<Account key="register" register />} /><Route path="/account" element={<Guard><ShopProfile /></Guard>} />
    <Route path="*" element={<p>页面不存在 <Link to="/">返回首页</Link></p>} />
  </Routes></main><CookieConsent advertising={advertising} accountKey={user?.id ?? 'guest'} /></>;
}
export default function App() {
  useEffect(() => { advertising.initializePersonalization(); }, []);
  return <BrowserRouter><ShopProvider><Site /></ShopProvider></BrowserRouter>;
}
