import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { ShopContext } from '../../hooks/useShopSession.js';
import { getData, mutate } from '../../api/business.js';
export default function ShopProvider({
  children
}) {
  const navigate = useNavigate();
  const [user, U] = useState(null),
    [loading, L] = useState(true);
  useEffect(() => {
    getData('session').then(U).catch(() => {}).finally(() => L(false));
  }, []);
  return <ShopContext.Provider value={{
    user,
    loading,
    login: async b => { const account = await mutate('login', b); U(account); return account; },
    logout: async () => {
      await mutate('logout', {});
      U(null);
      navigate('/', { replace: true });
    },
    update: async b => U(await mutate('profile', b))
  }}>{children}</ShopContext.Provider>;
}
