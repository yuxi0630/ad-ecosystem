import { BrowserRouter, Routes, Route, Link, Navigate } from 'react-router-dom';
import ShopProvider from './features/account/ShopProvider.jsx';
import { useShopSession } from './hooks/useShopSession.js';
import Catalog from './features/catalog/Catalog.jsx';
import ShopHeader from './features/catalog/ShopHeader.jsx';
import Account from './features/account/Account.jsx';
import Merchant from './features/merchant/Merchant.jsx';
import Consent from './components/Consent.jsx';
import './styles.css';
import './storefront.css';
function Guard({ children, merchant = false }) {
  const { user, loading } = useShopSession();
  if (loading) return <p>加载中…</p>;
  return !user ? <Navigate to="/login" /> : merchant && user.role !== 'MERCHANT' ? <p>仅商家可访问此页面</p> : children;
}
function Site() {
  return <><ShopHeader /><main><Routes>
    <Route path="/" element={<Catalog />} /><Route path="/products" element={<Catalog />} /><Route path="/products/:id" element={<Catalog detail />} />
    <Route path="/login" element={<Account />} /><Route path="/register" element={<Account register />} /><Route path="/account" element={<Guard><Account profile /></Guard>} />
    <Route path="/merchant" element={<Guard merchant><Merchant /></Guard>} /><Route path="*" element={<p>页面不存在 <Link to="/">返回首页</Link></p>} />
  </Routes></main><footer className="shop-footer"><div className="shop-container"><Link to="/">栖物优选</Link><Link to="/products">浏览全部商品</Link></div></footer><Consent /></>;
}
export default function App() { return <BrowserRouter><ShopProvider><Site /></ShopProvider></BrowserRouter>; }
