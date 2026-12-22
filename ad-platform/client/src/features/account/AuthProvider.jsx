import { useEffect, useState } from "react";
import { AuthContext } from "../../hooks/useAuth.js";
import { getCurrentUser, loginAccount, logoutAccount } from "../../api/auth.js";
export default function AuthProvider({ children }) {
  const [user, setUser] = useState(null),
    [loading, setLoading] = useState(true),
    [error, setError] = useState("");
  useEffect(() => {
    let active = true;
    getCurrentUser()
      .then((u) => {
        if (active) setUser(u);
      })
      .catch((e) => {
        if (active && e.status !== 401) setError(e.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    const expire = () => {
      setUser(null);
      setError("登录状态已失效，请重新登录");
    };
    window.addEventListener("session-expired", expire);
    return () => {
      active = false;
      window.removeEventListener("session-expired", expire);
    };
  }, []);
  const clearSession = () => {
    setUser(null);
    setError("");
  };
  const login = async (data) => {
    const u = await loginAccount(data);
    setUser(u);
    setError("");
    return u;
  };
  const logout = async () => {
    await logoutAccount();
    clearSession();
  };
  return (
    <AuthContext.Provider
      value={{ user, loading, error, login, logout, clearSession }}
    >
      {error && (
        <div className="global-notice" role="alert">
          {error}
          <button className="dialog-dismiss" type="button" aria-label="关闭提示" onClick={() => setError("")}>×</button>
        </div>
      )}
      {children}
    </AuthContext.Provider>
  );
}
