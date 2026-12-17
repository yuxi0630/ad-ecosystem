import { useParams } from "react-router-dom";
import MemberView from "./MemberView.jsx";
export default function MemberPage({
  admin = false
}) {
  const {
    id
  } = useParams();
  return <MemberView key={admin ? id : "me"} admin={admin} id={admin ? id : undefined} />;
}
