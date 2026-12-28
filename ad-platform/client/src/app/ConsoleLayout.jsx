import { useState } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useAuth } from "../hooks/useAuth.js";
import { labels, roleHome } from "../constants.js";
import Icon from "../components/Icon.jsx";

const memberNavigation = {
  ADMIN: { to: "/admin/members", label: "会员管理" },
  ADVERTISER: { to: "/membership", label: "会员信息与入驻状态" },
  PUBLISHER: { to: "/publisher/website", label: "媒体网站与入驻状态" },
};
const businessItems = {
  products: "创建广告",
  ads: "广告管理",
  slots: "广告位管理",
  interests: "兴趣档案",
  reports: "统计报表",
  settlements: "历史结算",
  logs: "操作日志",
};
const roleItems = {
  ADMIN: ["ads", "slots", "interests", "reports", "settlements", "logs"],
  ADVERTISER: ["products", "ads", "reports", "settlements"],
  PUBLISHER: ["slots", "reports", "settlements"],
};

export default function ConsoleLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const home = roleHome[user.role];
  const items = [
    { to: home, label: "工作台", icon: "dashboard", end: true },
    { ...memberNavigation[user.role], icon: "members" },
    ...roleItems[user.role].map(key => ({
      to: home + "/" + key,
      label: key === "ads" && user.role === "ADVERTISER" ? "投放管理" : businessItems[key],
      icon: key,
    })),
    { to: "/account", label: "个人账号", icon: "members" },
  ];
  const [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  async function signOut() {
    setBusy(true);
    setError("");
    try {
      await logout();
      navigate('/login', { replace: true, state: null });
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="shell">
      <aside className="console-sidebar">
        <NavLink className="console-brand" to={home} aria-label="广告平台首页">
          <span className="brand-icon"><Icon name="brand" size={20} /></span>
          广告管理平台
        </NavLink>
        <nav aria-label="控制台导航">
          {items.map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end}>
              <Icon name={item.icon} />
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>
      </aside>
      <div className="main">
        <header className="console-header">
          <div className="header-context">
            <span>{labels[user.role]}</span>
          </div>
          <div className="header-account">
            <NavLink className="header-user" to="/account">{user.username}</NavLink>
            <button className="sign-out" type="button" disabled={busy} onClick={signOut}>
              <Icon name="logout" size={16} />
              {busy ? "正在退出…" : "退出登录"}
            </button>
          </div>
        </header>
        <main className="content">
          {error && (
            <p className="error" role="alert">
              {error}
            </p>
          )}
          <Outlet />
        </main>
      </div>
    </div>
  );
}
