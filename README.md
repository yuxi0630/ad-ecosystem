# 多站点广告投放生态圈

本项目由电商网站、广告平台、新闻网站和社交网站组成，实现从网站入驻、商品同步、广告审核与投放，到曝光点击、计费报表和内部结算的完整业务流程。四个站点独立运行、独立存储，通过后端 API 协作。

## 在线访问与体验

| 网站 | 在线地址 | 可以体验的内容 |
| --- | --- | --- |
| 栖物优选 · 电商 | [shop.simimelody.online](https://shop.simimelody.online) | 浏览、搜索商品，查看详情，注册后收藏和评论 |
| 广告平台 | [ads.simimelody.online](https://ads.simimelody.online) | 按角色查看会员、商品、广告、广告位、报表与结算 |
| 澄明资讯 · 新闻 | [news.simimelody.online](https://news.simimelody.online) | 按栏目阅读、搜索新闻，注册后点赞和评论，查看广告 |
| 拾光图文 · 社交 | [social.simimelody.online](https://social.simimelody.online) | 浏览、搜索图文，注册后发布动态、互动及管理个人内容 |

### 体验账号

**密码均为 `123456`**。各站账号独立，请在对应网站登录；平台会员分为投放商和广告位提供者。

| 登录网站 | 角色 | 用户名 | 登录后入口 | 主要查看内容 |
| --- | --- | --- | --- | --- |
| [电商登录](https://shop.simimelody.online/login) | 商城管理员（运营者） | `ecommerce` | `/merchant` | 商品上下架、商品维护、分类标签、商品推广 |
| [新闻登录](https://news.simimelody.online/login) | 新闻管理员 | `newsadmin` | `/admin` | 用户、新闻、评论、预留广告位管理 |
| [社交登录](https://social.simimelody.online/login) | 社交管理员 | `socialadmin` | `/admin` | 用户、图文、评论、预留广告位管理 |
| [广告平台登录](https://ads.simimelody.online/login) | 平台管理员 | `admin` | `/admin` | 会员及广告审核、广告位、兴趣、全局报表、结算和操作日志 |
| [广告平台登录](https://ads.simimelody.online/login) | 广告投放商 | `ecommerce` | `/advertiser` | 商城入驻信息、同步商品、创建和管理广告、费用报表 |
| [广告平台登录](https://ads.simimelody.online/login) | 新闻广告位提供者 | `news` | `/publisher` | 新闻站入驻信息、广告位绑定、投放报表及收益 |
| [广告平台登录](https://ads.simimelody.online/login) | 社交广告位提供者 | `social` | `/publisher` | 社交站入驻信息、广告位绑定、投放报表及收益 |

体验普通用户功能时，可在电商、新闻和社交网站的“登录 / 注册”页面自行注册。管理员登录后会进入管理后台，不能替代普通用户体验。切换广告平台角色时请先退出登录。

## 项目功能

| 模块 | 包含功能 |
| --- | --- |
| 电商网站 | 商品分类、搜索、详情、收藏、评论、个人中心；商品维护、上下架、分类标签管理及向平台同步商品 |
| 广告平台 | 投放商和广告位提供者入驻、网站管理权授权、会员审核、凭据签发与推送、商品关联、广告创建与审核、启停投放、广告位绑定 |
| 新闻网站 | 栏目阅读、搜索、新闻详情、点赞、评论和个人中心；用户、内容、评论及预留广告位管理 |
| 社交网站 | 图文浏览、搜索、发布、互动和个人中心；用户、图文、评论及预留广告位管理 |
| 推荐与广告 SDK | 根据有效兴趣及内容相关性选择广告，无匹配时回退；广告加载、可见曝光判断、点击上报、事件去重及失败补发 |
| 费用与报表 | CPM / CPC 计费、预算校验、曝光点击统计、费用流水、媒体收益、日结及内部结算 |
| 账号与授权 | 独立账号体系、网站管理员确认授权、登录失败限流、修改密码后撤销旧会话、服务端权限控制 |

## 整体业务流程

```mermaid
flowchart TD
    A[网站运营者在平台注册会员] --> B[跳转对应网站，管理员确认授权]
    B --> C[平台管理员审核入驻并签发凭据]
    C --> D[商城向平台同步商品]
    D --> E[投放商选择商品，创建广告并送审]
    E --> F[平台管理员审核，投放商启动投放]
    C --> G[媒体提供预留位置，广告位提供者在平台绑定]
    F --> H[媒体页面请求广告，平台筛选并推荐]
    G --> H
    H --> I[SDK 展示广告，上报可见曝光和点击]
    I --> J[平台去重、预算校验和 CPM / CPC 计费]
    J --> K[更新报表、费用流水、媒体收益及日结]
```

- **入驻与授权**：登记网站必须属于已配置的受信站点。网站管理员明确同意后才能提交入驻申请，登录本身不代表授权；平台审核通过后向网站后端推送凭据。
- **商品与广告**：商城维护商品，平台使用同步的商品副本创建广告。广告审核通过后还需启动投放，商品下架、广告停用、到期或预算耗尽都会影响展示。
- **广告位与展示**：网站预先实现页面挂载位置，媒体管理员管理预留位置，平台广告位提供者完成绑定。只有位置及广告均符合条件时才展示。
- **事件与计费**：CPM 按曝光计费，CPC 按点击计费；曝光需满足素材加载、页面可见、可见比例及持续时间条件，实际扣费还需通过预算校验。
- **个性化**：已授权账号可通过联系方式匹配摘要使用账号兴趣；匿名跨站兴趣依赖可选 Cookie 同意和同步。拒绝可选 Cookie 不影响正常浏览。

## 项目结构

```text
ad-ecosystem/
├── README.md                     项目介绍、体验入口与运行说明
├── ad-platform/                  广告平台
│   ├── client/                   React 前端：管理员、投放商、广告位提供者界面
│   └── server/                   Spring Boot 后端：审核、投放、计费、报表等
├── ecommerce/                    电商网站
│   ├── client/                   商城前台与运营后台
│   └── server/                   商品、账号、收藏评论及商品同步服务
├── news-media/                   新闻网站
│   ├── client/                   新闻阅读、用户中心与媒体后台
│   └── server/                   新闻、互动、广告接入及管理服务
├── social-media/                 社交网站
│   ├── client/                   图文社区、发布、个人中心与媒体后台
│   └── server/                   图文、互动、广告接入及管理服务
├── ad-sdk/                       广告加载、个性化、曝光点击与事件补发
├── shared/                       跨站共用实现
│   ├── ui/                       授权、账号安全、广告卡片及媒体后台组件
│   ├── http/                     媒体 HTTP 请求与 CSRF 处理
│   ├── security/                 后端登录限流、密码及会话安全
│   └── server/                   媒体管理、站点接入及广告服务
├── database/                     本地新环境的数据库和角色初始化
├── deploy/docker/                Docker 部署配置与镜像导出工具
└── docs/assets.md                第三方图片来源与许可核对清单
```

前端按 `src/api`（接口）、`src/hooks`（状态与交互）、`src/features`（业务页面）组织。后端按 `controller`（请求入口）、`service`（业务逻辑）、`dao`（数据库访问）划分；各站 `src/main/resources` 保存应用配置和 SQL，`src/test` 保存测试。

### 技术与系统边界

前端使用 React、React Router 和 Vite；后端使用 Java 21、Spring Boot、Spring Security 和 Spring JDBC；数据库使用 PostgreSQL，线上使用 Docker Compose 和 Nginx。

| 应用目录 | 本地前端 | 后端端口 | 数据库 | 数据库角色 / 变量前缀 |
| --- | --- | --- | --- | --- |
| `ecommerce` | [localhost:3001](http://localhost:3001) | 8081 | `ecommerce_db` | `ecommerce_app` / `ECOMMERCE` |
| `ad-platform` | [localhost:3002](http://localhost:3002) | 8082 | `advertising_db` | `advertising_app` / `AD_PLATFORM` |
| `news-media` | [localhost:3003](http://localhost:3003) | 8083 | `news_db` | `news_app` / `NEWS_MEDIA` |
| `social-media` | [localhost:3004](http://localhost:3004) | 8084 | `social_db` | `social_app` / `SOCIAL_MEDIA` |

各站使用独立数据库及数据库角色，不跨库查询业务数据。浏览器请求本站同源 `/api`，开发时由 Vite 代理，部署后由 Nginx 转发；站点之间通过后端 API 交换商品、授权凭据及广告事件。

## 本地运行

仅在线体验时无需执行本节。源码运行需要 Java 21、Node.js 22.12 或满足锁定依赖引擎要求的更新版本，以及 PostgreSQL。后端附带 Maven Wrapper。

### 1. 初始化数据库

在全新的本地环境中，以 PostgreSQL 管理员执行一次：

```bash
psql -U postgres -d postgres -f database/create-databases.sql
```

随后在 psql 中为四个角色分别设置密码：

```text
\password advertising_app
\password ecommerce_app
\password news_app
\password social_app
```

### 2. 配置并启动后端

参考各站 `server/.env.example`，将变量注入终端环境或 IDE 启动配置。Spring Boot 不会自动读取 `.env.example` 或 `.env`。

- 四站均配置对应前缀的 `*_DB_HOST/PORT/NAME/USERNAME/PASSWORD`，数据库名称使用上表中的明确值。
- 广告平台配置 `AD_PLATFORM_ADMIN_USERNAME/PASSWORD`；商城配置 `ECOMMERCE_OPERATOR_PASSWORD`，用于首次创建运营者 `ecommerce`。已有账号不会因重启自动重置密码。
- 平台凭据使用 `AD_PLATFORM_CREDENTIAL_KEY`（32 字节随机值的 Base64 编码）。新建本地环境可由应用生成并保存在用户目录；已有环境需沿用原密钥。
- 参与站设置 `SITE_PUBLIC_URL`、`PLATFORM_PUBLIC_URL` 和 `PLATFORM_API_URL`；平台设置各受信站点的公开地址及后端 API 地址。公开地址用于浏览器授权回跳，API 地址用于服务端通信。
- 本地 HTTP 使用 `*_COOKIE_SECURE=false`，HTTPS 部署使用 `true`。站点凭据通过授权流程获得，密钥和 API Secret 不放入前端变量。

在四个独立终端中分别进入各站 `server` 目录运行：

```powershell
.\mvnw.cmd spring-boot:run
```

Linux / macOS 使用 `./mvnw spring-boot:run`。本地默认执行 `schema.sql`，三个内容站还会加载 `data.sql`；现有数据库的初始化与变更需先核对数据，不能把建库脚本当作重置或迁移脚本。

<details>
<summary>本地新闻 / 社交管理员授权</summary>

先在目标媒体站注册普通账号，再由数据库维护者在对应媒体库授予权限。以新闻站为例：

```bash
psql -h 127.0.0.1 -U news_app -d news_db -v username=YOUR_ACCOUNT
```

在该 psql 会话中执行：

```sql
\set ON_ERROR_STOP on
BEGIN;
CREATE TEMP TABLE administrator_target ON COMMIT DROP AS
SELECT id FROM users
WHERE username=:'username' AND login_enabled AND NOT is_test_account;
DO $check$
BEGIN
    IF (SELECT count(*) FROM administrator_target) <> 1 THEN
        RAISE EXCEPTION 'Expected one enabled, non-test media user';
    END IF;
END;
$check$;
WITH granted AS (
    INSERT INTO website_administrators(user_id)
    SELECT id FROM administrator_target
    ON CONFLICT DO NOTHING
    RETURNING user_id
)
UPDATE users SET security_version=security_version+1
WHERE id IN (SELECT user_id FROM granted);
SELECT u.username FROM users u JOIN website_administrators a ON a.user_id=u.id
WHERE u.id IN (SELECT id FROM administrator_target);
COMMIT;
```

确认返回目标用户名后重新登录，进入 `/admin`。社交站改用 `social_app` 和 `social_db`。该操作不会重置用户密码。

</details>

### 3. 启动前端

在四个独立终端中分别进入各站 `client` 目录运行：

```bash
npm ci
npm run dev
```

访问上表中的本地前端地址。前端 `VITE_API_BASE_URL` 默认使用 `/api`，可参考各站 `client/.env.example`。

## 检查与构建

在各站 `client` 目录执行：

```bash
npm run lint
npm run build
```

在各站 `server` 目录执行 `./mvnw test` 和 `./mvnw package`（Windows 使用 `.\mvnw.cmd`）。在仓库根目录运行 SDK 和共享请求测试：

```bash
node --test ad-sdk/tests/*.test.mjs shared/http/tests/*.test.mjs
```

广告平台前端另有 `npm run check:routes`、`npm run check:reporting` 和 `npm run check:media-ads`，前置条件见对应脚本。数据库集成测试通过 `RUN_*_DB_TEST` 环境开关启用，未启用时跳过；应使用独立测试数据库，具体开关见测试类。

## Docker 部署与维护

现有部署配置见 [deploy/docker/compose.yaml](deploy/docker/compose.yaml)，包含四个 Java 后端、四个 PostgreSQL 实例和一个前端 Nginx。宿主机 Nginx 负责 HTTPS，转发至 `127.0.0.1:18080`；数据库和后端不向宿主机发布端口。

仓库配置面向已有服务器部署，依赖 `env/`、`state/`、`build/` 以及服务器上的证书和代理配置，**不能直接作为全新环境的一键启动文件**。环境文件使用 `format: raw`，需使用支持此配置的 Compose 版本。

在服务器运行目录 `/opt/ad-ecosystem-docker` 中检查运行状态：

```bash
docker compose ps
docker compose logs --tail=100 ad-platform
docker compose logs --tail=100 news-media
```

更新时先构建并验证源码，将目标 JAR 放到 `build/<应用>/app.jar`，前端产物放到 `build/web/sites/<应用>/`，再重建对应镜像并更新容器，例如：

```bash
docker compose build ecommerce
docker compose up -d --no-deps --wait ecommerce
```

备份需覆盖四库、`env/`、`state/`、平台原始加密密钥、Compose、镜像版本和 HTTPS 配置，并存放在源码目录之外。不要执行 `docker compose down -v`，它会删除数据库卷。现有迁移环境禁用了启动 SQL 初始化；含 SQL 结构变更的版本需先验证并执行迁移，替换镜像不会自动更新数据库结构。

`deploy/docker/export-images.py` 用于导出当前部署使用的镜像。镜像归档不包含数据库记录、运行配置或凭据，不能单独用作完整备份。
