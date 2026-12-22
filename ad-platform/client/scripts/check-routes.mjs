import assert from "node:assert/strict";
import { createServer } from "vite";
import React from "react";
import { renderToString } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";

// Render the real route tree with an explicit session fixture; no business records
// or statistics are supplied. This checks composition and client-side access gates.
const server = await createServer({
  cacheDir: ".cache/route-check",
  optimizeDeps: { noDiscovery: true, include: [] },
  server: { middlewareMode: true },
  appType: "custom",
});
try {
  const { default: AppRoutes } = await server.ssrLoadModule(
    "/src/app/routes.jsx",
  );
  const { AuthContext } = await server.ssrLoadModule("/src/hooks/useAuth.js");
  function render(path, role, loading = false) {
    const user = role
      ? { username: "route-check", role, status: "ACTIVE" }
      : null;
    return renderToString(
      React.createElement(
        MemoryRouter,
        { initialEntries: [path] },
        React.createElement(
          AuthContext.Provider,
          {
            value: {
              user,
              loading,
              error: "",
              login: async () => {},
              logout: async () => {},
              clearSession() {},
            },
          },
          React.createElement(AppRoutes),
        ),
      ),
    ).replace(/<!--.*?-->/g, "");
  }
  const cases = [
    ["/login", null, "<h1>登录平台</h1>"],
    ["/register", null, "注册与会员入驻"],
    ["/admin", "ADMIN", "系统管理员"],
    ["/advertiser", "ADVERTISER", "广告投放商"],
    ["/publisher", "PUBLISHER", "广告位提供者"],
    ["/admin/members", "ADMIN", "查询"],
    ["/admin/ads", "ADMIN", "广告管理"],
    ["/admin/interests", "ADMIN", "用户兴趣档案"],
    ["/admin/logs", "ADMIN", "操作日志"],
    ["/admin/reports", "ADMIN", "统计报表"],
    ["/advertiser/ads", "ADVERTISER", "<h1>投放管理</h1>"],
    ["/publisher/slots", "PUBLISHER", "广告位管理"],
    ["/publisher/settlements", "PUBLISHER", "历史结算"],
    ["/admin/members/12", "ADMIN", "正在加载"],
    ["/membership", "ADVERTISER", "正在加载"],
    ["/publisher/website", "PUBLISHER", "正在加载"],
    ["/account", "ADMIN", "修改密码"],
    ["/account", "ADVERTISER", "修改密码"],
    ["/account", "PUBLISHER", "修改密码"],
    ["/forbidden", "ADVERTISER", "403"],
    ["/missing", "ADMIN", "404"],
  ];
  for (const [path, role, text] of cases)
    assert.ok(render(path, role).includes(text), path + " " + role);
  for (const [path, role] of [
    ["/admin/members", null],
    ["/membership", null],
    ["/account", null],
    ["/admin/members", "ADVERTISER"],
    ["/admin/logs", "ADVERTISER"],
    ["/admin/interests", "PUBLISHER"],
    ["/admin", "PUBLISHER"],
    ["/publisher", "ADVERTISER"],
    ["/advertiser", "PUBLISHER"],
    ["/membership", "ADMIN"],
    ["/login", "ADMIN"],
    ["/register", "PUBLISHER"],
  ])
    assert.equal(render(path, role), "", path + " must redirect");
  assert.ok(render("/admin", null, true).includes("正在检查登录状态"));
  const { default: AdEditor } = await server.ssrLoadModule(
    "/src/features/campaigns/AdEditor.jsx",
  );
  const editor = renderToString(React.createElement(AdEditor, {
    ad: {
      title: "测试广告", description: "广告文案", productId: 42,
      imageUrl: "https://example.test/ad.jpg", billingType: "CPC",
      unitPrice: 1, totalBudget: 100, startTime: "2026-12-23", endTime: "2026-12-24",
    },
  }));
  assert.match(editor, /商品标识<input(?=[^>]*readonly="")(?=[^>]*value="42")[^>]*>/i);
  console.log("Passed 34 route, role and session checks and the ad product ID read-only check.");
} finally {
  await server.close();
}
