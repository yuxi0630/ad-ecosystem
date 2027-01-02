import { useLoginCooldown } from '../../../../../shared/ui/useLoginCooldown.js';
import { useState } from "react";
import { NavLink, useLocation, useNavigate } from "react-router-dom";
import { loginDestination } from '../../authDestination.js';
import { registerAccount } from "../../api/auth.js";
import { useAuth } from "../../hooks/useAuth.js";
import ApplicationFields from "../members/ApplicationFields.jsx";
import Icon from "../../components/Icon.jsx";
import "../../../../../shared/ui/password-visibility.css";
import "./auth.css";

export default function AuthPage({ register, connecting = false }) {
  const [data, setData] = useState({ role: "ADVERTISER", application: {} }),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [success, setSuccess] = useState(false),
    [showPassword, setShowPassword] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const cooldown = useLoginCooldown(register);

  async function submit(e) {
    e.preventDefault();
    if (cooldown.locked) return;
    setBusy(true);
    setError("");
    try {
      if (register) {
        const result = await registerAccount(data);
        if (result.authorizationUrl) {
          window.location.assign(result.authorizationUrl);
          return;
        }
        setSuccess(true);
      } else {
        const user = await login({ username: data.username, password: data.password });
        if (!connecting) navigate(loginDestination(location.state?.from, user.role), { replace: true });
      }
    } catch (e) {
      setError(cooldown.start(e) ? '' : e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className={"auth-page" + (register ? " auth-page-register" : "")}>
      <section className="auth-panel">
        <div className="auth-brand"><span className="brand-icon"><Icon name="brand" size={20} /></span>广告管理平台</div>
        {!success && !connecting && <nav className="auth-nav" aria-label="平台账号">
          <NavLink to="/login">登录</NavLink>
          <NavLink to="/register">注册</NavLink>
        </nav>}
        <h1>{connecting ? "登录广告平台以继续授权" : register ? "注册与会员入驻" : "登录平台"}</h1>
        {success ? (
          <>
            <p className="auth-notice" role="status">注册成功，入驻申请已提交。登录后可查看审核状态。</p>
            <NavLink className="auth-submit" to="/login">前往登录</NavLink>
          </>
        ) : (
          <form onSubmit={submit}>
            <div className="auth-credentials">
              <label>
                用户名
                <input
                  name="username" disabled={cooldown.locked}
                  required
                  pattern={register ? "[A-Za-z0-9_]{3,64}" : undefined}
                  maxLength={register ? 64 : undefined}
                  title={register ? "3–64 位字母、数字或下划线" : undefined}
                  autoComplete="username"
                  placeholder={register ? "3–64 位字母、数字或下划线" : "输入用户名"}
                  value={data.username || ""}
                  onChange={(e) => setData({ ...data, username: e.target.value })}
                />
              </label>
              <div className="auth-password">
                <label htmlFor="platform-password">
                  密码
                  <input
                    id="platform-password"
                    name="password" disabled={cooldown.locked}
                    required
                    type={showPassword ? "text" : "password"}
                    minLength={register ? 6 : undefined}
                    maxLength={register ? 72 : undefined}
                    autoComplete={register ? "new-password" : "current-password"}
                    placeholder={register ? "至少 6 个字符" : "输入密码"}
                    value={data.password || ""}
                    onChange={(e) => setData({ ...data, password: e.target.value })}
                  />
                </label>
                <button className="auth-password-toggle password-visibility" type="button"
                  aria-label={showPassword ? "隐藏密码" : "显示密码"} aria-controls="platform-password"
                  data-password-visible={showPassword} onClick={() => setShowPassword(value => !value)} />
              </div>
            </div>
            {register && (
              <fieldset className="auth-application">
                <legend>入驻信息</legend>
                <fieldset className="auth-role">
                  <legend>合作身份</legend>
                  <div>
                    {[["ADVERTISER", "广告投放商"], ["PUBLISHER", "广告位提供者"]].map(([role, label]) =>
                      <label key={role}><input type="radio" name="role" value={role} checked={data.role === role}
                        onChange={() => setData({ ...data, role })} />{label}</label>)}
                  </div>
                </fieldset>
                <div className="auth-website">
                  <ApplicationFields value={data.application} setValue={(application) => setData({ ...data, application })} />
                </div>
              </fieldset>
            )}
            {(cooldown.message || error) && (
              <p className="auth-notice auth-error" role="alert">
                {cooldown.message || error}
              </p>
            )}
            <button className="auth-submit" type="submit" disabled={busy || cooldown.locked}>
              {busy
                ? "正在提交…"
                : register
                  ? "验证网站管理权并提交申请"
                  : "登录平台"}
            </button>
          </form>
        )}
      </section>
    </main>
  );
}
