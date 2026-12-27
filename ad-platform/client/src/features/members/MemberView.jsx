import { businessDateTime } from "../../utils.js";
import { labels } from "../../constants.js";
import { useMember } from "../../hooks/useMember.js";
import Badge from "../../components/Badge.jsx";
import ApplicationFields from "./ApplicationFields.jsx";
import { DetailFields } from "../../components/DetailFields.jsx";

export default function MemberView({ admin = false, id }) {
  const {
    member,
    error,
    busy,
    reason,
    setReason,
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
  const websiteDetails = (
    <section className="card">
      <h2>
        {admin ? "网站资料" : member.member_type === "PUBLISHER"
          ? "媒体网站信息"
          : "会员与网站信息"}
      </h2>
      <DetailFields fields={[
        ['会员名称', member.member_name], ['会员类型', labels[member.member_type]],
        ['网站名称', member.website_name], ['所属账号', member.account?.username],
        ['网站地址', member.website_url, true],
        ['审核状态', <Badge value={member.review_status} plain />], ['会员状态', <Badge value={member.status} plain />],
        ['申请时间', businessDateTime(member.created_at)], ['审核时间', member.reviewed_at ? businessDateTime(member.reviewed_at) : '尚未审核'],
        ...(member.rejection_reason ? [['驳回原因', member.rejection_reason, true]] : []),
      ]} />
      {admin && (
        <div className="actions member-status-actions">
          <button
            className={member.status === "ACTIVE" ? "danger" : undefined}
            disabled={busy}
            onClick={() =>
              act("/status", "PUT", {
                status: member.status === "ACTIVE" ? "DISABLED" : "ACTIVE",
              })
            }
          >
            {member.status === "ACTIVE" ? "停用会员" : "启用会员"}
          </button>
        </div>
      )}
      {!admin && !(
        member.review_status === "APPROVED" && member.status === "ACTIVE"
      ) && (
        <p className="notice member-status-notice">审核通过且正常启用后，才可开展正式广告业务。</p>
      )}
    </section>
  );
  const credentials = admin && (
    <section className="card">
      <h2>网站接口凭证</h2>
      {member.credential ? (
        <DetailFields single fields={[[ '凭证状态', <Badge value={member.credential.status} plain /> ]]} />
      ) : (
        <p className="muted">尚未分配接口凭证。</p>
      )}
      {member.credential?.status === "ACTIVE" && (
        <p className="muted">重新生成后，网站需要重新授权。</p>
      )}
      <div className="actions">
        <button
          disabled={busy || member.review_status !== "APPROVED" || member.status !== "ACTIVE"}
          onClick={() => act("/credentials", "POST")}
        >
          {member.credential ? "重新生成" : "生成凭证"}
        </button>
        {member.credential?.status === "ACTIVE" && (
          <button className="secondary" disabled={busy} onClick={() => act("/credentials", "DELETE")}>
            停用凭证
          </button>
        )}
      </div>
    </section>
  );
  const reviewForm = (
    <section className="card">
      <h2>审核申请</h2>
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
    </section>
  );
  const reviewHistory = (
    <section className="card">
      <h2>审核记录</h2>
      {member.reviews.length ? (
        member.reviews.map(r => <div className="member-review-entry" key={r.id}>
          <div><Badge value={r.result} plain /></div>
          <div>{r.reviewer_name || '—'} · {businessDateTime(r.created_at)}{r.reason && <p className="muted">{r.reason}</p>}</div>
        </div>)
      ) : (
        <p className="muted">暂无审核记录。</p>
      )}
    </section>
  );
  return (
    <div className="member-detail-sections">
      <div className="page-heading">
        <h1>{member.website_name}</h1>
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
      {admin ? (
        <>
          {websiteDetails}
          {member.review_status === "PENDING" && reviewForm}
          {credentials}
          {reviewHistory}
        </>
      ) : (
        <>
          {websiteDetails}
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
          {reviewHistory}
        </>
      )}
    </div>
  );
}
