# 多站点广告精准投放生态圈

四个独立 React + Vite / Java 21 + Spring Boot 站点。各后端使用 Spring MVC、Spring Security、Spring JDBC 和独立的 PostgreSQL 数据库。广告平台负责入驻、投放审核、访客关联、推荐、计费和结算，电商与媒体通过签名 API 协作。

| 站点 | 前端 | 后端 | 数据库 / 角色 |
| --- | --- | --- | --- |
| 栖物优选 | 3001 | 8081 | `ecommerce_db` / `ecommerce_app` |
| 广告平台 | 3002 | 8082 | `advertising_db` / `advertising_app` |
| 澄明资讯 | 3003 | 8083 | `news_db` / `news_app` |
| 拾光图文 | 3004 | 8084 | `social_db` / `social_app` |

## 本地运行

1. 安装 JDK 21、Node.js、npm 和 PostgreSQL。用 PostgreSQL 管理员执行 [四库初始化脚本](database/create-databases.sql)，分别设置四个角色的登录密码。独立数据库首次启动会执行各自的 `server/src/main/resources/schema.sql`。对于以前的本地数据库，可显式设置 `*_DB_NAME` 延续原库，避免把旧数据视为新库。
2. 参考四站的 `server/.env.example`，将数据库连接参数设置到各服务进程环境。Spring Boot 不读取该示例文件。广告平台需要首次管理员用户名和强密码。使用本机 PostgreSQL 新库时，广告平台首次启动会在当前系统用户的主目录中生成 `.ad-ecosystem/ad-platform/credential.key`，以后重启复用。部署时可通过 `AD_PLATFORM_CREDENTIAL_KEY` 提供 32 字节随机值的 Base64 编码，连接远程数据库时必须设置。已有凭证的数据库需继续使用原密钥。
3. 每站在 `server` 执行 `./mvnw spring-boot:run`，Windows 使用 `mvnw.cmd spring-boot:run`。在 `client` 执行 `npm ci` 和 `npm run dev`。四站前端在开发和构建时均调用真实 API，业务数据保存在各自的 PostgreSQL 数据库。
4. 用管理员审核一个投放商和两个媒体会员，分别签发站点凭证。各站在平台登记的网站地址须与对应后端的 `SITE_PUBLIC_URL` 一致，包括协议、域名和端口。商城运营者首次点击「创建广告」时，登录商城对应的投放商账号并授权。媒体运营者登录广告平台，在「媒体网站与入驻状态」里点击「连接广告平台」，再从媒体站的接入页完成授权。也可以直接打开新闻站 `http://localhost:3003/ad-platform` 或图文站 `http://localhost:3004/ad-platform` 发起。三个站点均通过一次性授权码取得凭证。商城默认运营账号为 `ecommerce`，可通过 `ECOMMERCE_LINKED_MERCHANT` 指定原有商家账号。
5. 在平台分别为新闻媒体创建横幅和侧边栏广告位，为图文媒体创建信息流广告位。商城公开注册仅创建消费者账号。商城后端首次创建运营者账号 `ecommerce`，本地演示初始密码为 `123456`，可在首次创建前通过 `ECOMMERCE_OPERATOR_PASSWORD` 覆盖。登录商城运营后台，创建并上架商品，再创建广告并提交审核。平台审核通过后，由投放商启动广告。
6. 使用同一个浏览器。商城和两个媒体站默认启用个性化广告，首次访问时自动完成 Cookie Sync。先在商城浏览商品详情，再访问新闻或图文站。达到有效曝光条件后，页面自动上报，可点击广告进入商品详情。平台报表展示真实事件及账单数据。
7. 在商城、新闻站或社媒站注册时，填写手机号或邮箱。同一个手机号或邮箱在同一站点只能注册一次。商城和媒体站的注册联系方式一致时，广告平台自动关联推荐档案。用另一个浏览器登录同一个媒体账号，即可根据登录商城后产生的浏览记录匹配广告。同一浏览器也通过 Cookie Sync 识别访客。新注册和已保存的联系方式会自动同步，平台只保存联系方式的匹配摘要。

使用独立主机名及 HTTPS 验证 Cookie Sync。三个参加站点需设置 `PLATFORM_PUBLIC_URL` 为浏览器可访问的平台源站，`PLATFORM_API_URL` 为服务端可访问的地址，并通过各自的 `SITE_PUBLIC_URL` 指定公开地址。各服务在 HTTPS 环境设置对应的 `*_COOKIE_SECURE=true`。

授权连接在回调后将站点凭证存入对应后端系统用户的 `.ad-ecosystem/<站点>/` 目录，重启时复用。远程站点须使用 HTTPS，并将各站前端同源的 `/api/` 路由转发给该站后端。已有环境变量凭证可作为尚未完成授权连接时的备用配置。广告平台重新生成凭证后，商城下次点击「创建广告」会先进入授权页，媒体站可在各自的接入页重新授权。

## 初始内容

初始化后，商城展示 26 个品类的 305 件系统商品，每件配一张独立的实拍或品牌图片，详情提供品牌、店铺、规格、库存、销量及示例评价。新闻站有 103 篇原创模拟资讯和 24 条示例评论，支持按阅读次数排序。图文站有 145 条原创动态和 157 条示例评论，登录用户可以实际发表评论、点赞和收藏。新闻来源、商城销量与评价、图文初始热度和社区账号均为模拟数据，真实用户产生的互动由后端记录。三个站点使用本地 PostgreSQL 和本地静态图片，并保留已有记录 ID 和用户内容。[照片来源及许可](docs/project-reference.md#配图来源与许可)

## 日志与测试

运行日志输出到控制台和各后端 `logs/<站点>.log`。用 `LOG_FILE` 指定路径，`LOG_MAX_FILE_SIZE`、`LOG_MAX_HISTORY`、`LOG_TOTAL_SIZE_CAP` 调整滚动设置。排查请求时使用响应的 `X-Trace-Id` 关联签名调用两端日志。平台管理员可在操作日志页面按模块、人员、结果、时间或 Trace ID 查询审计。

- 四个前端分别执行 `npm run lint` 和 `npm run build`，平台另有 `npm run check:routes`。

接口、数据规则与验收记录见 [后端接口](docs/project-reference.md#接口与业务规则)、[数据库设计](docs/project-reference.md#数据库设计)、[需求与开发计划](docs/requirements.md) 和 [验收记录](docs/project-reference.md#联调与验收)。各模块职责及清理说明见 [代码结构](docs/code-structure.md)。

