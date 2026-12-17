import { toSnakeCase, formatDateTime } from "../../utils.js";
import { labels } from "../../constants.js";
import { fields } from "./fields.js";
import { useMember } from "../../hooks/useMember.js";
import Badge from "../../components/Badge.jsx";
import ApplicationFields from "./ApplicationFields.jsx";
export default function MemberView({ admin = false, id }) {
  const {
    member,
    error,
    busy,
    reason,
    setReason,
    secret,
    setSecret,
    notice,
    draft,
    setDraft,
    act,
  } = useMember(admin, id);
  if (!member)
    return (
      <>
        <h1>会员详情</h1>
        {error ? (
          <p className="error" role="alert">
            {error}
          </p>
        ) : (
          <p>正在加载…</p>
        )}
      </>
    );
  return (
    <>
      <div className="page-heading">
        <div>
          <h1>{member.member_name}</h1>
        </div>
        <div>
          <Badge value={member.review_status} /> <Badge value={member.status} />
        </div>
      </div>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {notice && (
        <p className="notice" role="status">
          {notice}
        </p>
      )}
      <section className="card">
        <h2>
          {member.member_type === "PUBLISHER"
            ? "媒体网站信息"
            : "会员与网站信息"}
        </h2>
        <dl>
          <dt>会员类型</dt>
          <dd>{labels[member.member_type]}</dd>
          {fields.map(([key, label]) => (
            <div className="dl-row" key={key}>
              <dt>{label}</dt>
              <dd>{member[toSnakeCase(key)]}</dd>
            </div>
          ))}
          <dt>审核时间</dt>
          <dd>
            {member.reviewed_at
              ? formatDateTime(member.reviewed_at)
              : "尚未审核"}
          </dd>
          <dt>驳回原因</dt>
          <dd>{member.rejection_reason || "—"}</dd>
        </dl>
        {!(
          member.review_status === "APPROVED" && member.status === "ACTIVE"
        ) && (
          <p className="notice">审核通过且正常启用后，才可开展正式广告业务。</p>
        )}
      </section>
      {!admin && member.review_status === "REJECTED" && (
        <section className="card">
          <h2>修改并重新提交</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              act("", "PUT", draft);
            }}
          >
            <ApplicationFields value={draft} setValue={setDraft} />
            <button disabled={busy}>重新提交审核</button>
          </form>
        </section>
      )}
      {admin && (
        <section className="card">
          <h2>审核与状态管理</h2>
          {member.review_status === "PENDING" && (
            <>
              <label>
                审核意见（驳回时必填）
                <textarea
                  maxLength={1000}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                />
              </label>
              <div className="actions">
                <button
                  disabled={busy}
                  onClick={() =>
                    act("/reviews", "POST", { result: "APPROVED" })
                  }
                >
                  审核通过
                </button>
                <button
                  className="danger"
                  disabled={busy || !reason.trim()}
                  onClick={() =>
                    act("/reviews", "POST", { result: "REJECTED", reason })
                  }
                >
                  驳回申请
                </button>
              </div>
            </>
          )}
          <div className="actions">
            <button
              className="secondary"
              disabled={busy}
              onClick={() =>
                act("/status", "PUT", {
                  status: member.status === "ACTIVE" ? "DISABLED" : "ACTIVE",
                })
              }
            >
              {member.status === "ACTIVE" ? "停用会员" : "启用会员"}
            </button>
            <button
              className="secondary"
              disabled={busy}
              onClick={() =>
                act("/account-status", "PUT", {
                  status:
                    member.account.status === "ACTIVE" ? "DISABLED" : "ACTIVE",
                })
              }
            >
              {member.account.status === "ACTIVE"
                ? "停用登录账号"
                : "启用登录账号"}
            </button>
            <span>账号：{labels[member.account.status]}</span>
          </div>
        </section>
      )}
      <section className="card">
        <h2>网站接口凭证</h2>
        {member.credential ? (
          <dl>
            <dt>Site ID</dt>
            <dd>
              <code>{member.credential.site_id}</code>
            </dd>
            <dt>API Key</dt>
            <dd>
              <code>{member.credential.api_key}</code>
            </dd>
            <dt>凭证状态</dt>
            <dd>
              <Badge value={member.credential.status} />
            </dd>
          </dl>
        ) : (
          <p className="muted">尚未分配接口凭证。</p>
        )}
        {admin && (
          <>
            <p className="muted">
              轮换立即替换旧凭证。密钥仅在生成后显示一次，请安全保存。
            </p>
            <div className="actions">
              <button
                disabled={
                  busy ||
                  member.review_status !== "APPROVED" ||
                  member.status !== "ACTIVE"
                }
                onClick={() => act("/credentials", "POST")}
              >
                {member.credential ? "轮换 / 重新生成" : "生成凭证"}
              </button>
              <button
                className="secondary"
                disabled={busy || member.credential?.status !== "ACTIVE"}
                onClick={() => act("/credentials", "DELETE")}
              >
                停用凭证
              </button>
            </div>
          </>
        )}
        {secret && (
          <div className="secret" role="status">
            <strong>请立即安全保存，此密钥不会再次显示</strong>
            <p>
              API Key：<code>{secret.apiKey}</code>
            </p>
            <p>
              API Secret：<code>{secret.apiSecret}</code>
            </p>
            <button className="secondary" onClick={() => setSecret(null)}>
              已保存，隐藏密钥
            </button>
          </div>
        )}
      </section>
      <section className="card">
        <h2>审核记录</h2>
        {member.reviews.length ? (
          member.reviews.map((r) => (
            <p key={r.id}>
              <Badge value={r.result} /> {r.reviewer_name} ·{" "}
              {formatDateTime(r.created_at)} {r.reason}
            </p>
          ))
        ) : (
          <p className="muted">暂无审核记录。</p>
        )}
      </section>
    </>
  );
}
