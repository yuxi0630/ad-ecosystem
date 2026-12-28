import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../hooks/useAuth.js";
export default function ProtectedRoute({
  roles
}) {
  const {
    user,
    loading
  } = useAuth();
  const location = useLocation();
  if (loading) return <p className="empty">正在检查登录状态…</p>;
  if (!user) return <Navigate replace to="/login" state={{
    from: location.pathname + location.search + location.hash
  }} />;
  if (roles && !roles.includes(user.role)) return <Navigate replace to="/forbidden" />;
  return <Outlet />;
}
