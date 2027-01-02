import { createCsrfRequest } from '../../../../shared/http/createCsrfRequest.js';

export const request = createCsrfRequest(async function send(path, options = {}, csrf) {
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
    if (
      response.status === 401 &&
      path !== "/auth/login" &&
      path !== "/auth/me"
    )
      window.dispatchEvent(new Event("session-expired"));
    const error = new Error(data?.message || "请求失败");
    error.status = response.status;
    error.retryAfterSeconds = Number(response.headers.get('Retry-After'));
    throw error;
  }
  return data?.code === "SUCCESS" ? data.data : data;
}, ['/auth/login', '/auth/logout', '/auth/password']);
