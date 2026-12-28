# 浏览器联调记录（2026-12-28）

使用独立浏览器会话访问本机四站，未修改用户浏览器的现有登录。新版社媒另用 `13004 → 18084` 临时前后端验证，数据库连接取自项目 IDE 的现有社媒配置，未停止原有 `3001–3004` / `8081–8084` 服务。

## 登录与 Cookie

| 场景 | 结果与证据 |
| --- | --- |
| 平台管理员登录、刷新与退出 | 登录进入 `/admin`；刷新后仍有管理员会话；退出后进入 `/login` |
| 商城、新闻注册与再次登录 | 测试账号注册后自动登录；退出后用同一账号重新登录成功，服务端 session 接口返回对应账号 |
| 社媒注册、登录与写操作 | 注册后自动登录；新版独立后端重新登录成功；发布、评论和点赞成功 |
| 同浏览器的四站会话 | 商城、新闻和社媒登录期间，平台仍保持自己的管理员身份，未覆盖为其他站点账号 |
| 三参与站匿名 Cookie Sync | 分别点击“接受全部 Cookie”，经过平台跳转后，三站 `/api/identity/consent` 均返回 `choice=granted`、`synced=true`、`needsSync=false`、`pending=false`、`connectionReady=true` |
| 社媒账号广告授权 | 登录后 consent 返回 `accountAllowed=true`、`accountPending=false`，可选 Cookie 与账号授权状态分别返回 |

三个参与站使用测试账号 `codex_browser_1228` 和保留测试域的邮箱地址；账号保留供重复验证，测试会话均已退出。社媒临时帖子 `5267` 及其测试评论、点赞已随帖子归档而隐藏，未删除用户自己的帖子。

## 跨域直连

在浏览器诊断页中，以 `credentials: include` 分别向四个 `808x` 后端发起跨源 GET 和带 JSON 头的 POST，请求均无法读取响应，得到 `Failed to fetch`。直接在地址栏打开社媒后端会话接口能够返回 JSON，说明地址栏访问与页面跨源 fetch 的结果不同。

另以每站自身前端 Origin 对后端 `/api/auth/csrf` 发送 OPTIONS（`Access-Control-Request-Method: POST`、`Access-Control-Request-Headers: content-type`）：

| Origin | 后端 | OPTIONS 状态 | Access-Control-Allow-Origin | Access-Control-Allow-Credentials |
| --- | --- | --- | --- | --- |
| `http://localhost:3001` | 8081 | 401 | 无 | 无 |
| `http://localhost:3002` | 8082 | 200 | 无 | 无 |
| `http://localhost:3003` | 8083 | 401 | 无 | 无 |
| `http://localhost:3004` | 8084 | 401 | 无 | 无 |

结论：当前支持的是前端同源 `/api` 代理模式，**不支持浏览器跨域直连**。仅将 `VITE_API_BASE_URL` 改为另一个源站不足以支持该方式；当前请求使用 `credentials: same-origin`，还需要明确的后端 CORS 白名单、凭证请求及对应 Cookie/CSRF 配置。本轮仅验证和记录，未扩大跨域访问权限。

`localhost` 的不同端口属于不同 Origin，但仍是同一 Site。本轮 Cookie Sync 结果不能替代真实不同域名、HTTPS、浏览器第三方 Cookie 限制下的验证；项目没有现成的不同域名 HTTPS 联调入口，因此这部分仍未验证。

## 社媒本人删除与界面

- 后端新增 `DELETE /api/posts/{id}`，需要登录及有效 CSRF；SQL 同时限定 `owner_id`、帖子 ID 和未归档状态，使用现有 `archived` 字段，不改数据库结构。
- 本人删除成功后，列表、详情、配图、评论和点赞收藏查询均隐藏该动态；历史数据保留。
- 浏览器验证：取消操作保留帖子；确认删除后，个人中心动态、点赞和评论计数即时清除；服务端详情返回 `NOT_FOUND`；非本人删除返回 404，匿名删除返回 401。
- 删除入口统一放入右上角省略号菜单，带确认、取消、错误提示、提交中防重复、点击外部和 Escape 关闭。
- 个人中心的动态、收藏和点赞列表使用独立 `ProfilePost` 卡片，显示分类、时间、内容摘要、配图及互动信息；删除成功后立即更新，不展示已归档帖子。
- 前端 lint / build 通过；社媒后端 26 项测试中 19 项通过、7 项数据库集成测试依既有环境开关跳过，无失败或错误。临时诊断 HTML、Vite 配置与临时服务在验证后清理；已确认 13004、18084 不再监听，用户原有 8081–8084 服务仍在运行。
