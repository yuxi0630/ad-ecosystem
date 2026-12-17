import { NavLink } from "react-router-dom";
export default function NotFound() {
  return <main className="content">
      <h1>404 · 页面不存在</h1>
      <p>请检查访问地址。</p>
      <NavLink to="/">返回首页</NavLink>
    </main>;
}
