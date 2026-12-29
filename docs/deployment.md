# 部署与运维

本文记录部署所需配置和维护要点。仓库不保存某台服务器的部署脚本、环境文件、数据库备份或证书；重新部署时，按目标环境生成 systemd 和 Nginx 配置。

## 部署组成

四个应用分别构建、运行和更新。建议使用 Linux、Java 21、PostgreSQL 和 Nginx，每个应用使用独立的数据库角色及服务账号。

| 应用 | 后端回环端口 | 数据库 | 建议服务名 |
| --- | --- | --- | --- |
| ecommerce | 8081 | ecommerce_db | adeco-ecommerce |
| ad-platform | 8082 | advertising_db | adeco-ad-platform |
| news-media | 8083 | news_db | adeco-news-media |
| social-media | 8084 | social_db | adeco-social-media |

## 构建与配置

1. 按[架构与开发](architecture.md)准备数据库和四个独立角色，注入各站所需环境变量。
2. 各站前端执行 `npm ci`、`npm run lint`、`npm run build`。
3. 各站后端执行 `./mvnw package`，确认构建和所需测试通过。
4. 将静态资源交给 Nginx，JAR 交给独立后端服务，保留共享源码的相对路径以供后续重建。
5. 配置域名、反向代理与 HTTPS，再检查登录、授权回跳及完整投放链路。

可采用以下目录约定，实际路径以生成的服务配置为准：

| 路径 | 用途 |
| --- | --- |
| `/opt/ad-ecosystem/<应用>/server/app.jar` | 发布后的可执行 JAR |
| `/var/www/ad-ecosystem/<应用>` | 前端静态资源 |
| `/etc/ad-ecosystem/<应用>.env` | 只允许服务管理者读取的运行配置 |
| `/var/lib/ad-ecosystem/<应用>` | 服务工作目录及持久化凭据 |
| `/var/backups/ad-ecosystem` | 源码目录之外的运维备份 |

## 后端服务

为每个应用配置独立的 systemd 服务，至少明确以下内容：

- `User`、`Group` 与 `WorkingDirectory` 使用本站服务账号和可写工作目录。
- `EnvironmentFile` 指向本站运行配置，`ExecStart` 指向对应 JAR。
- 使用 `-Duser.home=<本站持久化目录>`，让本地密钥与站点凭据在重启后继续可用。
- 使用 `Restart=on-failure`，合理设置 JVM 内存及数据库连接池大小。
- 配置 `SERVER_ADDRESS=127.0.0.1`，后端和数据库不直接作为浏览器公开入口。

环境变量需要由服务实际注入。仅复制 `.env.example` 或在磁盘创建 `.env` 文件不会使 Spring Boot 自动读取。

生产环境中，参与站的 `SITE_PUBLIC_URL`、`PLATFORM_PUBLIC_URL` 使用实际 HTTPS 地址；`PLATFORM_API_URL` 和平台的各站 `*_API_URL` 使用可达的内部地址。平台同时配置三站 `*_PUBLIC_URL`，与注册授权使用的公开地址一致。

各站设置 `*_COOKIE_SECURE=true`。反向代理转发 Host、客户端地址和协议；使用转发头时配置相应的 Spring 转发头策略，并限定可信代理范围。

已有环境必须沿用原 `AD_PLATFORM_CREDENTIAL_KEY` 或原本地密钥文件。密钥与已保存的凭据有对应关系，不能在重新部署时任意替换。

## Nginx 与 HTTPS

每个站点单独配置域名和静态根目录：

- `/api/` 转发到对应的后端回环端口，并设置适当的请求大小和超时。
- SPA 路由回退到 `index.html`，避免刷新详情页时返回 404。
- `index.html` 使用重新校验策略，API 响应不缓存。
- HTTPS 证书按实际域名申请和续期，已有证书配置不被初始 HTTP 配置覆盖。

配置变更后先执行 `nginx -t`，成功后再加载配置。部署工具及配置文件将在实际部署时按环境生成。

## 媒体管理员

新闻站和社交站没有公开的管理员注册入口。先在目标媒体站注册普通账号，再由数据库维护者对**对应媒体库**授予管理权限，不创建固定弱密码，也不重置该用户已有密码。

例如，使用新闻库连接并传入已注册用户名：

```bash
psql -h 127.0.0.1 -U news_app -d news_db -v username=YOUR_ACCOUNT
```

在该 psql 会话执行：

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

确认返回目标用户名，再重新登录媒体站，账号将直接进入 `/admin`。社交站使用 `social_app`、`social_db` 连接后执行同一流程。不要在广告平台库或其他业务库执行此授权。

## 更新与回退

前端更新需重新构建并发布静态文件；只更新前端通常不必重启后端。后端更新先保留当前 JAR、配置及数据库备份，再发布新 JAR 并重启对应服务。

共享前端或 SDK 变更需要重建引用它的前端，共享 Java 变更需要重建引用它的后端。包含 `schema.sql` 变更时，应先在测试环境验证迁移；仅换回旧 JAR 不保证能回退已经变化的数据结构。

服务安装后可按实际单元名检查状态及日志：

```bash
systemctl status adeco-news-media --no-pager
journalctl -u adeco-news-media -n 100 --no-pager
nginx -t
```

## 备份与恢复

备份应覆盖四个数据库、运行环境配置、平台加密密钥、各站持久化凭据、代理和服务配置，以及当前可用版本。备份保存在源码目录之外并限制读取权限；本地旧联调快照不能替代运行环境备份。

下面为数据库维护者在 Linux 上执行的导出示例：

```bash
(
  set -e
  umask 077
  backup_dir="/var/backups/ad-ecosystem/$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$backup_dir"
  for db in advertising_db ecommerce_db news_db social_db; do
    (cd /tmp && runuser -u postgres -- pg_dump -Fc "$db") > "$backup_dir/$db.dump"
  done
)
```

检查各次导出成功并验证恢复可用性，再转存到独立存储。四库导出不是同一时刻的快照；需要跨站一致性时，应在维护窗口暂停写入。恢复前核对来源、目标库、数据时间和应用版本，先在独立测试库验证。

## 排错

| 现象 | 优先检查 |
| --- | --- |
| 页面打不开 | DNS、网络入口、Nginx、证书 |
| 页面正常但 API 返回 502 | 后端服务、端口、环境变量、Nginx 错误日志 |
| 登录异常 | 后端可用性、HTTPS、Cookie、账号状态和临时锁定 |
| 授权回跳失败 | 申请有效期、公开 URL、本站管理员权限 |
| 商品未同步 | 入驻状态、凭据、商城运营账号和同步任务日志 |
| 媒体没有广告 | 站点连接、预留位置、平台广告位和投放资格 |

分享日志前去除密码、密钥和用户隐私信息。排错不通过删除密钥、数据库或凭据目录来“重新初始化”。
