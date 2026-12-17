import { request } from "./request.js";
export const getCurrentUser = () => request("/auth/me");
export const loginAccount = body => request("/auth/login", {
  method: "POST",
  body
});
export const registerAccount = body => request("/auth/register", {
  method: "POST",
  body
});
export const logoutAccount = () => request("/auth/logout", {
  method: "POST"
});
export const changePassword = body => request("/auth/password", {
  method: "PUT",
  body
});
