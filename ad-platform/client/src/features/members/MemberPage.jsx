import { Link, useParams } from "react-router-dom";
import MemberView from "./MemberView.jsx";
export default function MemberPage({
  admin = false
}) {
  const {
    id
  } = useParams();
  const detail = <MemberView key={admin ? id : "me"} admin={admin} id={admin ? id : undefined} />;
  if (!admin) return detail;
  return (
    <>
      <Link className="member-back-link" to="/admin/members">
        <span aria-hidden="true">←</span> 返回会员列表
      </Link>
      <div className="admin-member-detail">{detail}</div>
    </>
  );
}
