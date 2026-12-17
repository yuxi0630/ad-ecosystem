import { useState, useEffect } from 'react';
import { ShopContext } from '../../hooks/useShopSession.js';
import { getData, mutate } from '../../api/business.js';
export default function ShopProvider({
  children
}) {
  const [user, U] = useState(null),
    [loading, L] = useState(true);
  useEffect(() => {
    getData('session').then(U).catch(() => {}).finally(() => L(false));
  }, []);
  return <ShopContext.Provider value={{
    user,
    loading,
    login: async b => U(await mutate('login', b)),
    logout: async () => {
      await mutate('logout', {});
      U(null);
    },
    update: async b => U(await mutate('profile', b))
  }}>{children}</ShopContext.Provider>;
}
