import { useState } from "react";
import { NavLink, useNavigate } from "react-router-dom";
import { registerAccount } from "../../api/auth.js";
import { useAuth } from "../../hooks/useAuth.js";
import ApplicationFields from "../members/ApplicationFields.jsx";
import Icon from "../../components/Icon.jsx";
export default function AuthPage({ register }) {
  const [data, setData] = useState({ role: "ADVERTISER", application: {} }),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [success, setSuccess] = useState("");
  const navigate = useNavigate();
  const { login } = useAuth();
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      if (register) {
        await registerAccount(data);
        setSuccess("注册成功，申请已进入待审核。请登录。");
      } else {
        await login({ username: data.username, password: data.password });
        navigate("/");
      }
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="public">
      <div className="auth-brand"><span className="brand-icon"><Icon name="brand" size={20} /></span>广告管理平台</div>
      <section className={"auth card" + (register ? " auth-register" : "")}>
        <h1>{register ? "注册与会员入驻" : "登录平台"}</h1>
        {success ? (
          <>
            <p role="status">{success}</p>
            <NavLink to="/login">前往登录 →</NavLink>
          </>
        ) : (
          <form onSubmit={submit}>
            <label>
              用户名
              <input
                required
                pattern="[A-Za-z0-9_]{3,64}"
                title="3–64位字母、数字或下划线"
                autoComplete="username"
                value={data.username || ""}
                onChange={(e) => setData({ ...data, username: e.target.value })}
              />
            </label>
            <label>
              密码
              <input
                required
                type="password"
                minLength={register ? 6 : 1}
                maxLength={72}
                autoComplete={register ? "new-password" : "current-password"}
                placeholder={register ? "至少6位，最多72字节" : ""}
                value={data.password || ""}
                onChange={(e) => setData({ ...data, password: e.target.value })}
              />
            </label>
            {register && (
              <>
                <label>
                  合作身份
                  <select
                    value={data.role}
                    onChange={(e) => setData({ ...data, role: e.target.value })}
                  >
                    <option value="ADVERTISER">广告投放商</option>
                    <option value="PUBLISHER">广告位提供者</option>
                  </select>
                </label>
                <ApplicationFields
                  value={data.application}
                  setValue={(a) => setData({ ...data, application: a })}
                />
              </>
            )}
            {error && (
              <p className="error" role="alert">
                {error}
              </p>
            )}
            <button disabled={busy}>
              {busy
                ? "正在提交…"
                : register
                  ? "注册并提交入驻申请"
                  : "登录平台"}
            </button>
          </form>
        )}
        <p className="auth-switch">
          {register ? "已有账号？" : "尚未加入？"}{" "}
          <NavLink to={register ? "/login" : "/register"}>
            {register ? "返回登录" : "注册与入驻"}
          </NavLink>
        </p>
        {import.meta.env.VITE_USE_MOCK !== "false" && <p className="demo-help">Mock 演示账号为 admin、advertiser、publisher。<br />统一密码为 demo123，演示注册账号也使用此密码。</p>}
      </section>
    </main>
  );
}
