# 多站点广告投放生态圈

连接电商、广告平台、新闻媒体和社交媒体的完整业务演示项目，覆盖网站入驻、商品同步、广告审核、推荐投放、曝光点击、计费和结算。

四个站点独立运行、独立存储，通过服务端 API 协作。适合学习多系统集成、广告投放链路及媒体网站运营后台的实现。

## 项目组成

| 应用 | 主要能力 | 本地入口 |
| --- | --- | --- |
| 栖物优选 · 电商 | 商品浏览、收藏、评论，运营后台及商品同步 | [localhost:3001](http://localhost:3001) |
| 广告平台 | 网站入驻、商品关联、广告审核、位置绑定、推荐、计费、报表和审计 | [localhost:3002](http://localhost:3002) |
| 澄明资讯 · 新闻 | 新闻阅读、点赞、评论，用户、内容和广告位管理 | [localhost:3003](http://localhost:3003) |
| 拾光图文 · 社交 | 图文发布、互动、个人中心，内容管理和广告展示 | [localhost:3004](http://localhost:3004) |

演示入口：[电商](https://shop.simimelody.online) · [广告平台](https://ads.simimelody.online) · [新闻](https://news.simimelody.online) · [社交](https://social.simimelody.online)

## 核心能力

- **业务闭环**：网站授权入驻后，商品同步到平台；广告经历创建、送审、审核、投放和停用。
- **推荐与投放**：结合有效兴趣、内容相关性、广告状态、预算和热度筛选候选，无兴趣匹配时提供回退策略。
- **事件与费用**：曝光可见性判断、点击上报、事件去重与补发；支持 CPM、CPC 计费和日结报表。
- **媒体运营**：管理员登录直接进入后台；管理用户、查看完整内容、隐藏或恢复帖子和评论、启停预留广告位置。
- **账号与授权**：各站账号隔离，支持登录限流、密码修改后的会话撤销，以及网站管理员对平台连接的确认。

## 系统架构

```mermaid
flowchart LR
    Shop[电商网站] -->|商品与兴趣信号| Platform[广告平台]
    News[新闻网站] -->|广告请求与事件| Platform
    Social[社交网站] -->|广告请求与事件| Platform
    Platform -->|广告素材| News
    Platform -->|广告素材| Social
    Shop --- ShopDB[(ecommerce_db)]
    Platform --- AdDB[(advertising_db)]
    News --- NewsDB[(news_db)]
    Social --- SocialDB[(social_db)]
```

浏览器访问本站同源 `/api`，站点之间由后端交换数据。平台使用商品副本创建广告，各应用不跨库读取业务数据。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 前端 | React、React Router、Vite |
| 后端 | Java 21、Spring Boot、Spring Security、Spring JDBC |
| 数据库 | PostgreSQL，四库四角色 |
| 部署 | Nginx、systemd、HTTPS |
| 共享能力 | React 组件、媒体 HTTP 请求、站点接入、账号安全、广告 SDK |

## 快速开始

### 1. 准备环境和数据库

安装 Java 21、Node.js 22.12 或满足锁文件引擎要求的更新版本，以及 PostgreSQL。项目附带 Maven Wrapper，无需另外安装 Maven。

在**新建的本地环境**中，用 PostgreSQL 管理账号执行：

```bash
psql -U postgres -d postgres -f database/create-databases.sql
```

随后为 `advertising_app`、`ecommerce_app`、`news_app`、`social_app` 设置各自的数据库密码。具体步骤见[架构与开发](docs/architecture.md)。

### 2. 配置并启动后端

参考四个 `server/.env.example`，将变量配置到终端环境或 IDE 启动配置中。Spring Boot **不会自动加载**这些示例文件。

配置数据库连接、平台初始管理员密码及商城运营者初始密码。在四个独立终端中，分别进入对应应用的 `server` 目录运行：

```bash
./mvnw spring-boot:run
```

Windows 使用 `mvnw.cmd spring-boot:run`。媒体管理员由已注册用户授予权限，见[部署与运维](docs/deployment.md#媒体管理员)。

### 3. 启动前端

在四个独立终端中，分别进入对应应用的 `client` 目录运行：

```bash
npm ci
npm run dev
```

访问上表中的本地入口。完整的站点授权、商品同步和广告投放顺序见[业务流程](docs/business-guide.md)。

## 目录结构

```text
ad-platform/     广告平台前端与后端
ad-sdk/          广告加载、个性化、可见曝光和事件补发
news-media/      新闻站前端与后端
social-media/    社交站前端与后端
ecommerce/       电商站前端与后端
shared/          共用 UI、HTTP、站点接入和账号安全
database/        新环境的数据库及角色初始化
docs/            架构、业务、部署与素材来源
```

## 检查与构建

各站前端：

```bash
npm run lint
npm run build
```

各站后端：

```bash
./mvnw test
./mvnw package
```

在仓库根目录运行 SDK 与共享请求测试：

```bash
node --test ad-sdk/tests/*.test.mjs shared/http/tests/*.test.mjs
```

部分数据库集成测试需要独立测试环境和显式环境开关，详见[测试说明](docs/architecture.md#测试与构建)。

## 文档

- [架构与开发](docs/architecture.md)：应用边界、文件职责、环境配置和测试。
- [业务流程](docs/business-guide.md)：角色、网站接入、广告投放与媒体运营。
- [部署与运维](docs/deployment.md)：部署配置要点、管理员授权、发布、备份与排错。
- [素材来源](docs/assets.md)：随附图片的来源与许可核对信息。

## 项目边界与许可

本项目为业务演示系统。网站接入面向已配置的受信站点；联系方式用于匹配，不代表已完成短信或邮箱所有权验证；结算是内部账单，不包含真实转账或提现。

初始商品、新闻和动态包含演示数据。当前仓库未附代码许可证；第三方素材的使用与再分发条件需按[来源清单](docs/assets.md)单独核对。
