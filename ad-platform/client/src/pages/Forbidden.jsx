import { NavLink } from "react-router-dom";
export default function Forbidden() {
  return <main className="content">
      <h1>403 · 无访问权限</h1>
      <p>当前账号没有访问此页面的权限。</p>
      <NavLink to="/">返回工作台</NavLink>
    </main>;
}
