# 架构与开发

## 应用边界

项目由四个独立 Spring Boot 应用及四个 React 前端组成。每个后端使用自己的 PostgreSQL 数据库和登录角色，站点间通过 API 协作，不直接读取对方的业务表。

| 应用 | 前端端口 | 后端端口 | 数据库 | 数据库角色 |
| --- | --- | --- | --- | --- |
| 电商 | 3001 | 8081 | ecommerce_db | ecommerce_app |
| 广告平台 | 3002 | 8082 | advertising_db | advertising_app |
| 新闻 | 3003 | 8083 | news_db | news_app |
| 社交 | 3004 | 8084 | social_db | social_app |

浏览器只请求本站同源 `/api`，开发时由 Vite 代理，部署后由反向代理转发。站点凭据保存在后端；前端构建变量不能承载数据库密码、平台加密密钥或站点 API Secret。

## 文件职责

| 位置 | 职责 |
| --- | --- |
| 各站 `client/src/api` | HTTP 请求及服务接口适配 |
| 各站 `client/src/hooks` | 会话、数据加载及交互状态 |
| 各站 `client/src/features` | 按业务组织的页面、组件和样式 |
| 各站 `server/.../controller` | 请求映射、输入校验及响应 |
| 各站 `server/.../service` | 业务规则、事务和任务编排 |
| 各站 `server/.../dao` | 参数化 SQL 与数据映射 |
| `shared/ui` | 公用授权、密码修改、内容展示等界面 |
| `shared/ui/admin` | 两个媒体站共用的管理员后台 |
| `shared/http` | 媒体 HTTP 客户端与 CSRF 状态处理 |
| `shared/server/.../admin` | 媒体后台管理接口和数据访问 |
| `shared/server/.../connection` | 网站授权、平台连接及预留广告位置协议 |
| `shared/server/.../media` | 媒体身份、广告事件、平台请求的共用实现 |
| `shared/security` | 登录限流、密码变更和会话撤销 |
| `ad-sdk` | 广告加载、个性化初始化、可见曝光、轮播及事件补发 |
| `database/create-databases.sql` | 新环境创建四库和四个数据库角色 |

媒体站的部分 Java 类是共享实现的本地适配器，负责依赖注入和站点配置。Spring Controller、配置类、启动任务和定时任务可能没有直接的 Java 调用，不能仅凭文本搜索无引用判断为废弃。

## 本地配置

### 数据库

仅在全新环境中执行：

```bash
psql -U postgres -d postgres -f database/create-databases.sql
```

随后进入 PostgreSQL 管理终端，为四个角色分别设置密码：

```text
\password advertising_app
\password ecommerce_app
\password news_app
\password social_app
```

该脚本不用于数据库迁移或重置现有环境。各站启动时通过 `schema.sql` 执行结构初始化与增量变更，三个内容站还会加载 `data.sql` 演示资料；修改这些文件前需要考虑已有数据及重复执行。

### 后端变量

完整示例位于各站 `server/.env.example`。需要将变量注入启动终端、IDE 或服务配置；Spring Boot 不自动读取 `.env.example`，也不会自动读取复制出来的 `.env`。

| 配置 | 说明 |
| --- | --- |
| `*_DB_HOST/PORT/NAME/USERNAME/PASSWORD` | 对应应用的数据库连接；数据库名称显式使用上表值 |
| `AD_PLATFORM_ADMIN_USERNAME/PASSWORD` | 首次创建平台管理员；已有管理员不会因重启自动重置密码 |
| `AD_PLATFORM_CREDENTIAL_KEY` | 32 字节随机值的 Base64 编码，用于平台持久化凭证；已有环境必须沿用原值 |
| `ECOMMERCE_OPERATOR_PASSWORD` | 首次创建商城运营者 `ecommerce` 的密码 |
| `SITE_PUBLIC_URL` | 参与站的浏览器公开地址 |
| `PLATFORM_PUBLIC_URL` | 平台的浏览器公开地址，本地为 `http://localhost:3002` |
| `PLATFORM_API_URL` | 平台的后端地址，本地为 `http://127.0.0.1:8082` |
| 平台的 `*_PUBLIC_URL`、`*_API_URL` | 三个受信站点的公开地址和后端地址 |
| `*_COOKIE_SECURE` | 本地 HTTP 为 `false`；HTTPS 部署时改为 `true` |

本地数据库未配置平台加密密钥时，程序会在用户目录下保存生成的密钥；已有站点凭证时不能删除或替换该密钥。媒体站通常通过网站授权流程取得凭据，`SITE_API_KEY/SECRET` 只作为后端可选配置使用。

前端可参考各站 `client/.env.example`，`VITE_API_BASE_URL` 默认使用 `/api`。修改前端环境变量后需要重新构建或重启开发服务器。

### 启动

在四个独立终端中分别启动各站后端：

```bash
cd news-media/server
./mvnw spring-boot:run
```

Windows 使用 `mvnw.cmd`。四个前端也分别启动：

```bash
cd news-media/client
npm ci
npm run dev
```

先确认数据库和后端可用，再通过 README 中的前端入口访问。

## 媒体后台

管理员由各站 `website_administrators` 授权，公开注册不授予管理权限。登录后统一进入 `/admin`；`/ad-positions`、`/ad-platform` 保留原入口兼容，网站授权保留独立回跳流程。

| 文件 | 职责 |
| --- | --- |
| `MediaAdminGate.jsx` | 在页面展示前确认管理员权限及跳转 |
| `MediaAdmin.jsx` | 后台布局、栏目切换和退出登录 |
| `MediaAdminRecords.jsx` | 用户、内容、评论表格及管理操作 |
| `MediaAdminConfirmation.jsx` | 操作确认弹窗 |
| `MediaAdminDetail.jsx` | 查看正文和配图 |
| `MediaPositionInventory.jsx` | 预留广告位查询、筛选及状态切换 |
| `media-admin.css` | 后台界面样式 |

文件集中在 `shared/ui/admin`。新闻发布页与后台预览使用同一正文组件，避免排版规则分叉。

帖子删除与管理员隐藏是独立状态：`archived` 表示不再可恢复的内容，`admin_hidden` 表示可由管理员恢复的隐藏。后台查询和修改排除已删除内容；作者仍可查看自己的隐藏记录并看到社区规则提示，其他用户不可见。用户删除评论会移除记录。已确认测试账号及内容由专门标记排除，不按模糊名称筛选正常用户。

## 测试与构建

每个前端执行：

```bash
npm run lint
npm run build
```

每个后端执行：

```bash
./mvnw test
./mvnw package
```

SDK 与共享请求测试在仓库根目录执行：

```bash
node --test ad-sdk/tests/*.test.mjs shared/http/tests/*.test.mjs
```

广告平台前端还提供 `npm run check:routes`、`check:reporting`、`check:media-ads` 及 `scripts/auth-destination.test.mjs`。具体前置条件见对应脚本。

数据库集成测试由 `@EnabledIfEnvironmentVariable` 控制，未配置时会跳过。媒体后台测试使用 `RUN_ADMIN_DB_TEST=true`，读取对应媒体站的数据库变量，并在新建 schema 中验证隐藏、恢复、作者权限和删除规则。运行时应连接独立测试实例。构建成功不代表数据库集成测试或部署环境已完成验证。

## 维护约定

新增功能按业务目录组织；跨站共享前先确认数据和权限边界一致。保留接口校验、参数化 SQL、事务边界及服务端权限检查，变更后运行受影响站点的构建和测试。

`node_modules`、`dist`、`target`、缓存和日志属于本地产物，已通过 Git 忽略。图片可能由数据库路径引用，删除前还需核对内容数据。运行凭据、数据库导出及备份保存在源码目录之外，不提交到 Git。素材出处集中在[素材来源](assets.md)。
