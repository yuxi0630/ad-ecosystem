import { useEffect, useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';

/** Resolve the site's administrator grant before rendering any reader-facing page. */
export default function MediaAdminGate({ request, user, loading, children }) {
  const location = useLocation();
  const [identity, setIdentity] = useState(null);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    if (!user) return;
    let active = true;
    request('/ad-platform/authorization').then(value => {
      if (active) setIdentity({ user, administrator: value.isAdministrator });
    }).catch(error => {
      if (active) setIdentity({ user, error });
    });
    return () => { active = false; };
  }, [request, user, attempt]);

  if (loading) return <p className="empty" role="status">正在确认登录状态…</p>;
  const adminPage = ['/admin', '/ad-positions', '/ad-platform'].includes(location.pathname.replace(/\/$/, ''));
  if (!user) return adminPage ? <Navigate replace to="/login" state={{ from: location.pathname + location.search }} /> : children;
  if (identity?.user !== user) return <p className="empty" role="status">正在确认账号权限…</p>;
  if (identity.error) return <section className="empty"><p role="alert">{identity.error.message}</p>
    {identity.error.status === 401 ? <a href="/login">重新登录</a> : <button onClick={() => setAttempt(value => value + 1)}>重试</button>}</section>;
  // Publisher authorization is an administrator workflow that must preserve its return parameters.
  if (identity.administrator && !adminPage && location.pathname !== '/publisher-authorization') return <Navigate replace to="/admin" />;
  if (!identity.administrator && adminPage) return <section className="empty"><p>仅网站管理员可以访问后台</p><Link to="/">返回首页</Link></section>;
  return children;
}
