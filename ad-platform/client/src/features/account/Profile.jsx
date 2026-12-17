import { useState } from "react";
import { useAuth } from "../../hooks/useAuth.js";
import { changePassword } from "../../api/auth.js";
import { labels } from "../../constants.js";
import Badge from "../../components/Badge.jsx";
export default function Profile() {
  const { user, clearSession } = useAuth();
  const [message, setMessage] = useState(""),
    [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    setBusy(true);
    try {
      await changePassword(Object.fromEntries(f));
      clearSession();
    } catch (e) {
      setMessage(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <h1>个人账号</h1>
      <p className="muted">账号身份与会员业务信息分别管理。</p>
      <section className="card">
        <dl>
          <dt>用户名</dt>
          <dd>{user.username}</dd>
          <dt>平台角色</dt>
          <dd>{labels[user.role]}</dd>
          <dt>账号状态</dt>
          <dd>
            <Badge value={user.status} />
          </dd>
        </dl>
      </section>
      <section className="card">
        <h2>修改密码</h2>
        <form onSubmit={submit}>
          <label>
            当前密码
            <input
              name="currentPassword"
              type="password"
              required
              autoComplete="current-password"
            />
          </label>
          <label>
            新密码
            <input
              name="newPassword"
              type="password"
              minLength={6}
              maxLength={72}
              required
              autoComplete="new-password"
            />
          </label>
          <p className="muted">至少6位，最多72字节。修改后需要重新登录。</p>
          <button disabled={busy}>更新密码</button>
          {message && (
            <p className="error" role="alert">
              {message}
            </p>
          )}
        </form>
      </section>
    </>
  );
}
