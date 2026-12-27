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
    ["/advertiser/products", "ADVERTISER", "<h1>创建广告</h1>"],
    ["/publisher/slots", "PUBLISHER", "广告位管理"],
    ["/publisher/settlements", "PUBLISHER", "历史结算"],
    ["/admin", "ADMIN", "会员总数"],
    ["/admin", "ADMIN", "会员入驻审核"],
    ["/admin", "ADMIN", "广告投放审核"],
    ["/admin/reports", "ADMIN", "全部商家"],
    ["/advertiser/reports", "ADVERTISER", "平均点击成本"],
    ["/publisher/reports", "PUBLISHER", "媒体收益"],
    ["/admin/settlements", "ADMIN", "广告主扣费记录"],
    ["/admin/settlements", "ADMIN", "媒体结算单"],
    ["/advertiser/settlements", "ADVERTISER", "实际扣费"],
    ["/publisher/settlements", "PUBLISHER", "本站收益"],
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
  assert.ok(!render('/advertiser/settlements', 'ADVERTISER').includes('媒体结算单'));
  assert.ok(!render('/publisher/settlements', 'PUBLISHER').includes('广告主账单'));
  assert.ok(!render('/advertiser/reports', 'ADVERTISER').includes('全部商家'));
  assert.ok(!render('/admin/slots', 'ADMIN').includes('新建广告位'));
  assert.ok(!render('/admin/slots', 'ADMIN').includes('兴趣概览'));
  assert.ok(!render('/admin/interests', 'ADMIN').includes('启用状态'));
  assert.ok(!render('/admin/interests', 'ADMIN').includes('新建广告位'));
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
    ["/advertiser/products", "PUBLISHER"],
    ["/advertiser/products", "ADMIN"],
    ["/advertiser/products", null],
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
      id: 1,
      title: "测试广告", description: "广告文案", productId: 42,
      imageUrl: "https://example.test/ad.jpg", billingType: "CPC",
      unitPrice: 1, totalBudget: 100, startTime: "2026-12-23", endTime: "2026-12-24",
    },
  }));
  assert.match(editor, /商品标识<input(?=[^>]*readonly="")(?=[^>]*value="42")[^>]*>/i);
  const creating = renderToString(React.createElement(AdEditor, {
    ad: { title: '', description: '', productId: 42, imageUrl: '', billingType: 'CPC', unitPrice: 1, totalBudget: 100 },
    products: [{ productId: 42, name: '待推广商品', bound: false }],
  }));
  assert.ok(creating.includes('创建广告') && creating.includes('待推广商品'));
  assert.ok(creating.includes('推广商品') && !creating.includes('绑定商品'));
  assert.ok(!creating.includes('readonly'));
  assert.ok(creating.includes('ad-editor-dialog') && creating.includes('ad-editor-footer'));
  assert.ok(creating.includes('ad-editor-billing') && creating.includes('投放开始日期'));
  assert.ok(!creating.includes('素材形式') && !creating.includes('素材尺寸'));
  const { default: AdDetails } = await server.ssrLoadModule('/src/features/campaigns/AdDetails.jsx');
  const details = renderToString(React.createElement(AdDetails, {
    ad: { id: 1, title: '小额计费广告', productId: 42, billingType: 'CPM', unitPrice: 1, totalBudget: 100, spentAmount: .001,
      startTime: '2026-12-26T16:00:00Z', endTime: '2027-01-01T16:00:00Z', auditStatus: 'APPROVED', deliveryStatus: 'ACTIVE' },
  }));
  assert.ok(details.includes('¥0.001'), 'A sub-cent charge must remain visible in ad details');
  assert.ok(details.includes('2026-12-27 00:00:00'), 'Ad times must use the business timezone');
  console.log('Passed route, role, session and ad creation/editing checks.');
} finally {
  await server.close();
}
