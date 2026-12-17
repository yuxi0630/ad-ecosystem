import { mockRequest } from "../mock/handler.js";
export const mockMode = import.meta.env.VITE_USE_MOCK !== "false";
let csrf;
export async function request(path, options = {}) {
  if (mockMode) return mockRequest(path, options);
  const method = options.method || "GET";
  if (!["GET", "HEAD"].includes(method) && !csrf)
    csrf = await request("/auth/csrf");
  let response;
  try {
    response = await fetch((import.meta.env.VITE_API_BASE_URL || "/api") + path, {
      credentials: "include",
      ...options,
      headers: {
        "Content-Type": "application/json",
        ...(csrf ? { [csrf.headerName]: csrf.token } : {}),
        ...options.headers,
      },
      body:
        options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch {
    throw new Error("无法连接服务器，请检查后端服务");
  }
  const text = await response.text();
  let data;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    throw new Error("服务器响应异常");
  }
  if (!response.ok) {
    if (response.status === 401) csrf = null;
    if (
      response.status === 401 &&
      path !== "/auth/login" &&
      path !== "/auth/me"
    )
      window.dispatchEvent(new Event("session-expired"));
    if (response.status === 403) csrf = null;
    const error = new Error(data?.message || "请求失败");
    error.status = response.status;
    throw error;
  }
  if (
    path === "/auth/login" ||
    path === "/auth/logout" ||
    path === "/auth/password"
  )
    csrf = null;
  return data;
}
