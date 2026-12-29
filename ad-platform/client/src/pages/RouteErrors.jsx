import { NavLink } from "react-router-dom";

export function Forbidden() {
  return (
    <main className="content">
      <h1>403 · 无访问权限</h1>
      <p>当前账号没有访问此页面的权限。</p>
      <NavLink to="/">返回工作台</NavLink>
    </main>
  );
}

export function NotFound() {
  return (
    <main className="content">
      <h1>404 · 页面不存在</h1>
      <p>请检查访问地址。</p>
      <NavLink to="/">返回首页</NavLink>
    </main>
  );
}
