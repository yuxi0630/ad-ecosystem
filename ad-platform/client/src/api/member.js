import { request } from "./request.js";
export const listMembers = (filters = {}) =>
  request("/admin/members?" + new URLSearchParams(filters));
export const getMember = (admin, id) =>
  request(admin ? "/admin/members/" + encodeURIComponent(id) : "/member/me");
// The own-member API never accepts a caller-provided account or member ID.
export function performMemberAction(admin, id, action, method, body) {
  const operations = {
    "/reviews": "POST",
    "/status": "PUT",
    "/account-status": "PUT",
    "/credentials": method === "DELETE" ? "DELETE" : "POST",
  };
  if (!admin) {
    if (action !== "" || method !== "PUT") throw new Error("无权限执行此操作");
    return request("/member/me", { method, body });
  }
  if (operations[action] !== method) throw new Error("不支持的会员操作");
  return request("/admin/members/" + encodeURIComponent(id) + action, {
    method,
    body,
  });
}
