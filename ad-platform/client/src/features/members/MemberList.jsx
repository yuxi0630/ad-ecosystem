import { useEffect, useState } from "react";
import { NavLink, useSearchParams } from "react-router-dom";
import { listMembers } from "../../api/member.js";
import { labels } from "../../constants.js";
import Badge from "../../components/Badge.jsx";
export default function MemberList() {
  const [params] = useSearchParams();
  const initialReview = params.get('state') || '';
  const [page,setPage]=useState(1);
  const [rows, setRows] = useState(null),
    [filter, setFilter] = useState({ name: "", type: "", state: initialReview }),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  async function load(f) {
    setBusy(true);
    setError("");
    try {
      setRows(await listMembers(f)); setPage(1);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    let active = true;
    listMembers({ state: initialReview })
      .then((r) => {
        if (active) setRows(r);
      })
      .catch((e) => {
        if (active) setError(e.message);
      });
    return () => {
      active = false;
    };
  }, [initialReview]);
  return (
    <>
      <h1>会员管理</h1>
      <form
        className="filters card"
        onSubmit={(e) => {
          e.preventDefault();
          load(filter);
        }}
      >
        <label>
          会员名称
          <input
            value={filter.name}
            onChange={(e) => setFilter({ ...filter, name: e.target.value })}
          />
        </label>
        <label>
          会员类型
          <select
            value={filter.type}
            onChange={(e) => setFilter({ ...filter, type: e.target.value })}
          >
            <option value="">全部类型</option>
            {["ADVERTISER", "PUBLISHER"].map((s) => (
              <option key={s} value={s}>
                {labels[s]}
              </option>
            ))}
          </select>
        </label>
        <label>
          审核状态
          <select
            value={filter.state}
            onChange={(e) => setFilter({ ...filter, state: e.target.value })}
          >
            <option value="">全部状态</option>
            {["PENDING", "APPROVED", "REJECTED"].map((s) => (
              <option key={s} value={s}>
                {labels[s]}
              </option>
            ))}
          </select>
        </label>
        <button disabled={busy}>{busy ? "查询中…" : "查询"}</button>
      </form>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      <section className="card business-list">
        <div className="table-wrap">
          <table className="member-table">
            <thead>
              <tr>
                <th scope="col">会员 / 网站</th>
                <th scope="col">类型</th>
                <th scope="col">审核状态</th>
                <th scope="col">启用状态</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              {rows?.slice((page-1)*6,page*6).map((m) => (
                <tr key={m.id}>
                  <td>
                    <strong>{m.member_name}</strong>
                    {m.website_name !== m.member_name && <small>{m.website_name}</small>}
                  </td>
                  <td>{labels[m.member_type]}</td>
                  <td>
                    <Badge value={m.review_status} />
                  </td>
                  <td>
                    <Badge value={m.status} />
                  </td>
                  <td>
                    <NavLink to={"/admin/members/" + m.id}>查看详情 →</NavLink>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!rows && !error && <p className="empty">正在加载会员…</p>}
        {rows?.length === 0 && (
          <p className="empty">没有符合条件的会员申请。</p>
        )}
        <div className="actions business-pagination"><button className="secondary" disabled={page===1} onClick={()=>setPage(page-1)}>上一页</button><span>{page} / {Math.max(1,Math.ceil((rows?.length||0)/6))}</span><button className="secondary" disabled={page*6 >= (rows?.length||0)} onClick={()=>setPage(page+1)}>下一页</button></div>
      </section>
    </>
  );
}
