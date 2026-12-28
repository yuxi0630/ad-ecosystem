# 项目参考手册

- [接口与业务规则](#接口与业务规则)
- [数据库设计](#数据库设计)
- [联调与验收](#联调与验收)
- [配图来源与许可](#配图来源与许可)

## 接口与业务规则

### 通用规则

新增 JSON 接口返回 `{code,message,data}`。无匹配广告时 `data` 为 null。广告平台既有账号和会员成功响应兼容此前客户端。浏览器写操作先获取 `GET /api/auth/csrf`，按返回的头名提交值，通过本站会话获取身份。用户或站点归属由服务器确定。

### 公开页面和会话接口

| 站点 | 路径 | 用途 |
| --- | --- | --- |
| 平台 | `/api/auth/{csrf,register,login,logout,me,password}` | CSRF、注册、登录、退出、会话与改密 |
| 平台 | `GET/PUT /api/members/me` | 自身资料及驳回后重提，保留 `/api/member/me` 兼容路径 |
| 平台 | `/api/admin/members` | 搜索、审核、会员及账号启停、凭证生成轮换与停用 |
| 平台 | `GET /api/admin/operation-logs[/{id}]` | 审计筛选、分页和详情，页码从 1 开始 |
| 平台 | `GET /api/admin/ads`，`POST /api/admin/ads/{id}/audit` | 广告列表及审核 |
| 平台 | `GET/POST /api/ads`，`GET/PUT /api/ads/{id}` | 本会员广告及编辑 |
| 平台 | `GET /api/advertiser/products`，`POST /api/advertiser/products/{id}/bind` | 审核通过的投放商查看所属站点商品；旧绑定接口兼容保留，创建广告无需调用 |
| 平台 | `POST /api/ads/{id}/submit`，`PUT /api/ads/{id}/status` | 提交审核与投放启停 |
| 平台 | `GET/POST /api/ad-slots`，`PUT /api/ad-slots/{id}` | 媒体广告位。绑定媒体授权接口提供的预留位置，生成唯一广告位 ID |
| 平台 | `GET /api/admin/interests[/{id}]`，`POST /api/admin/interests/{id}/rebuild`，`DELETE /api/admin/interests/{id}` | 档案、历史、重算和清理 |
| 平台 | `GET /api/statistics`，`GET /api/settlements` | 查询自身权限内的统计及账单 |
| 电商 | `/api/{session,register,login,logout,profile}` | 消费者和商家账号 |
| 电商 | `GET /api/products[/{id}]`，`GET /api/merchant/products` | 在售目录和商家自己的商品 |
| 电商 | `POST /api/products`，`PUT/DELETE /api/products/{id}`，`PUT /api/products/{id}/status` | 商品维护 |
| 电商 | `GET/POST /api/{categories,tags}` | 分类和标签管理；旧 `/api/submissions` 及撤回接口返回 410 |
| 媒体 | `GET /api/articles[/{id}]`，`GET /api/content-categories` | 内容与栏目 |
| 媒体 | `GET /api/ad?slot=...&contextCategory=...`，`POST /api/events/{impression,click}` | 广告请求与上报 |
| 图文 | `/api/auth/{session,register,login,logout}`，`POST /api/profile` | 图文账号与资料 |
| 图文 | `POST /api/posts`，`GET/POST /api/comments`，`DELETE /api/comments/{id}`，`GET /api/reactions`，`PUT /api/reactions/{postId}` | 动态、评论与互动，图片最大 1 MiB |

统计接受 `from`、`to`、`adId`、`advertiserId`、`mediaSiteId`、`slotId` 和 `daily`。按上海自然日统计服务器收件时间，CTR 以百分数返回。`GET /api/reporting/options` 提供当前身份可查询的广告、商家、媒体和广告位；无曝光广告可在报表中显示为零。管理员可筛选全局商家，投放商强制限定本人广告，媒体强制限定本站且只返回本站分成。

财务页使用 `GET /api/billing/records` 查询逐笔记录，支持上述主体及日期过滤，以及 `result`、`page`、`pageSize`（默认 10，最大 50）。返回 `items`、筛选范围内的 `total`、`amount`、`chargedCount`、`skippedCount`，汇总不受当前页影响。投放商只得到自身扣费金额，媒体只得到本站收益，完整分成字段仅管理员可读。旧接口 `GET /api/statistics/charges` 仍保留最近 100 条的兼容行为。

历史账单使用 `GET /api/settlements/history`，接受 `kind=ADVERTISER|PUBLISHER`、`from`、`to`、`memberId`、`page`、`pageSize`，返回分页账单及金额合计。`GET /api/settlements/{id}/records` 在后端校验账单归属后返回当日成功计费来源；其他投放商或媒体不能通过账单编号越权读取。账单状态 `SETTLED` 表示内部日结完成，不表示转账或提现。原 `GET /api/settlements` 列表保持兼容。

操作日志列表接受 `operatorId`、`module`、`action`、`result`、`startTime`、`endTime`、`traceId`、`page`、`size`（最大 100）。

### 站点签名和同步

站点服务端调用平台 `/api/site/**`。头包含 `X-Api-Key`、`X-Site-Timestamp`（秒级 Unix 时间）、`X-Site-Nonce`（UUID）、`X-Trace-Id`（UUID）和 `X-Site-Signature`（小写十六进制）。签名为 HMAC-SHA256。签名原文按方法、路径、时间、随机数、追踪标识、原始请求体的 SHA-256 十六进制摘要顺序用换行分隔。跨站签名请求不带查询串。有效期为五分钟，同一站点的随机数只能使用一次。

商城和媒体站均由已审核、已启用的网站会员授权接入。广告平台验证登记的站点及回调地址，授权码仅能由具备原始校验值的网站后端使用一次。API Secret 只由站点后端兑换取得。

- `PUT /api/site/products` 同步商品名称、描述、图片、分类、标签、展示链接及是否可推广。版本较旧的更新被忽略；相同版本允许补齐新同步字段。收到下架或删除状态后暂停投放。电商按商品版本及同步协议修订号持久化待同步状态，后台有超时和重试。
- 商家通过平台会话调用 `GET /api/advertiser/products` 查看自有站点目录，在「创建广告」选择自有上架商品并填写广告资料，以 `POST /api/ads` 确认送审时自动建立商品关联；关联、广告和审计在同一事务内提交，取消表单或资料校验失败不会写入关联，点击「确认」直接进入待审核，编辑确认后也重新送审，通过后启动投放。后端校验会员审核及启用状态、站点凭证、商品归属、绑定和上下架状态，绑定及创建成功记录事务审计。
- 原 `POST /api/site/ads` 返回 410，商城不再创建、提交或撤回广告。已有广告及审核记录保留，签名站点仍可查询历史 `GET /api/site/ads/{id}`。
- 三个参与站的 `GET/POST /api/identity/consent` 读取或保存可选 Cookie 选择 `granted|denied`，同时返回当前登录账号的 `accountAllowed`、`accountVersion` 和 `accountPending`。账号授权和 Cookie 选择独立：注册页默认勾选且后端强制校验 `advertisingAuthorized=true`，登录后默认使用账号推荐；Cookie 首次选择通过页面底部横幅完成，不提供广告偏好或撤回入口。必要的登录、选择记录 Cookie 不受可选 Cookie 拒绝影响。Cookie 选择和平台通知按版本持久化并重试，匿名用户同意后才执行顶层跳转同步，账号推荐不以此为前提。详细范围见 [身份与事件可靠性](identity-and-events.md)。
- `POST /api/site/events/browse` 携带 `visitorId`、`consentVersion`、`accountConsentVersion` 和可选 `accountSubject`。账号浏览按注册授权版本校验，不依赖 Cookie 许可或映射；匿名浏览按 Cookie 授权版本和映射校验。平台以已同步商品分类标签为准，按站点与事件 ID 去重。旧授权版本事件不能恢复已失效的历史。
- `POST /api/site/ads/request` 由媒体代理，输入 `adSlotId`、`positionCode`、`siteCode`、`contextCategory`、可选 `visitorId` 与 `accountSubject`。账号标识以本站账号授权和同步状态为准，与可选 Cookie 分别发送；平台校验媒体和商城账号授权后优先关联账号档案，无账号历史时回退有效 Cookie 档案，无兴趣匹配时按真实点击数、曝光数优先选择热门广告，同热度或无统计数据时随机选择。媒体事件先写入 `ad_event_outbox` 再返回 `ACCEPTED`，表示本站已接收，不代表平台已计费；后台按原事件标识退避重试，永久拒绝标记为 `REJECTED`。

### 推荐和账单

平台在有效历史窗口内按半衰期计算浏览权重。默认窗口 30 天、半衰期两天。候选仍按站点及商品精确匹配或标签 Jaccard 相似度召回，默认相似阈值为 0.2。排序时，精确匹配的单次浏览信号为时间权重，相似匹配为时间权重乘以标签相似度的半值。相关性取最强信号，商品兴趣由信号累加后用 `1 − exp(−信号总和)` 压缩至 0–1。兴趣分数由商品兴趣和归一化类别兴趣按 75% 和 25% 组成。总分权重默认是相关性 0.4、兴趣 0.4、商业价值 0.2。CPC 商业价值用平滑 CTR 换算成千次预期价值，按候选最大值归一化。同分按广告 ID 排序。无有效相关广告时，从剩余合格广告中按真实点击数、曝光数依次降序选择热门广告，同热度随机；所有剩余候选均无曝光和点击时等概率随机补齐；同页按广告 ID 去重。素材默认采用响应式展示，媒体模板负责各自的位置布局。广告也可以声明 slotFormat 和 creativeSize，平台强制匹配固定规格。

配送记录固化计费模式、单价及媒体分成比例。SDK 在素材加载、页面可见且 50% 可见持续一秒后上报曝光。SDK 通过 sessionStorage 暂存未确认事件，断网恢复、重新加载和页面恢复可见时补发；重试复用原 eventId、deliveryId 和事件时间。媒体持久化后由后台继续重试，服务重启可恢复。浏览器队列最多 100 条、最长 23 小时，平台仍按分发后的 24 小时有效期校验，不承诺浏览器关闭且尚未送达本站的事件必达。有效事件按分发和事件 ID 去重。点击可先于曝光。CPM 每次曝光扣减单价的千分之一，CPC 每次点击扣减单价。计费事务包含事件、预算原子扣减、收益拆分和流水。预算不足仍记录已接收的有效事件与未计费原因。媒体分成默认 70%，流水精确保留份额，按上海自然日结账时舍入两位小数。自动结账在上海时间 00:10 执行，管理员可调用 `POST /api/admin/settlements/close` 补算已结束日期。

## 数据库设计

| 库 | 初始化与增量 DDL | 数据所有者 |
| --- | --- | --- |
| advertising_db | [平台 schema.sql](../ad-platform/server/src/main/resources/schema.sql) | 平台账号、会员、站点凭证、投放、兴趣、计费及结算 |
| ecommerce_db | [电商 schema.sql](../ecommerce/server/src/main/resources/schema.sql) | 消费者、商家、商品、分类、标签；旧本地广告提交表仅保留历史 |
| news_db | [新闻 schema.sql](../news-media/server/src/main/resources/schema.sql) | 新闻栏目、新闻、本站访客及本地广告位 |
| social_db | [图文 schema.sql](../social-media/server/src/main/resources/schema.sql) | 图文账号、帖子、评论、点赞收藏、本站访客及本地广告位 |

[角色及数据库初始化](../database/create-databases.sql) 为四库分配不同登录角色，撤销其他角色通过 PUBLIC 建立业务库连接的权限。跨库关系通过业务标识和 REST API 表达，站点 DAO 只读写本站数据库。商城、新闻和社媒分别在本库的 `schema.sql` 执行后加载同目录的 `data.sql`，其中包含商品、稿件和帖子等初始内容。

### 平台关系

```mermaid
erDiagram
    accounts ||--o| members : "申请入驻"
    members ||--o{ member_reviews : "审核"
    members ||--o| site_credentials : "分配站点"
    site_credentials ||--o{ site_products : "同步商品"
    site_products ||--o{ ads : "关联商品"
    ads ||--o{ ad_audit_records : "审核"
    site_credentials ||--o{ ad_slots : "管理广告位"
    platform_visitors ||--o{ cookie_identity_mapping : "关联访客"
    platform_visitors ||--o{ browse_events : "采集行为"
    platform_visitors ||--o| user_interest_profiles : "兴趣档案"
    ad_slots ||--o{ ad_delivery_records : "记录分发"
    ads ||--o{ ad_delivery_records : "记录分发"
    ad_delivery_records ||--o| impression_records : "唯一曝光"
    ad_delivery_records ||--o| click_records : "唯一点击"
    ad_delivery_records ||--o| billing_records : "唯一计费"
    members ||--o{ settlements : "自然日账单"
    accounts ||--o{ operation_logs : "记录管理操作"
```

### 约束、事务与一致性

- 广告与站点商品用 `(site_id,product_id)` 关联。电商状态同步按商品版本接收，防止过时更新覆盖新状态。商品同步不会改变平台维护的 `bound_at` 绑定时间；历史广告对应商品在升级时保留绑定。新增商品默认未绑定，商城 `catalog_sync_revision` 用于升级后自动补同步商品资料。
- Cookie 映射以 `(site_id,local_visitor_id)` 为主键。身份同步凭证限时消费。站点签名按站点及随机数防重放。撤回清理兴趣资料及现有跨站映射。
- 浏览事件由 `(site_id,event_id)` 去重。曝光、点击各自以分发 ID 为主键，同时用事件 ID 唯一约束防止同一个事件被分发到另一条记录。
- 有效事件、预算扣减及当次流水在同一事务中。扣减以剩余预算为条件原子更新。未能收费的事件写入原因。账单按 `(statement_date,kind,member_id)` 唯一。金额列保留单次 CPM 结果精度，分成最多保留 11 位小数，出账统一舍入两位。
- 审计成功记录和管理变更同事务提交。广告审核、会员审核和计费流水各自权威。审计查询基于时间、操作者、模块和 Trace ID 索引。
- 三个参与站点各保存本站访客授权。媒体在本库绑定已分发广告和本站浏览器会话，事件代理先验证本地归属，再让平台校验所属媒体和投放记录。

## 联调与验收

本次广告创建流程验证：两端前端 ESLint、生产构建和平台路由/角色及广告创建编辑检查通过；平台后端回归覆盖自动商品关联、站点归属、未审核/停用及下架拦截、无效资料不建立关联、广告草稿及旧站点提交停用。商城后端验证连接状态、旧提交接口 410 及商品快照数据。以下既有跨站联调记录属于此前流程；本次尚未在真实数据库与浏览器重跑完整注册、创建广告、投放和计费链路。

测试环境为 Java 21、Spring Boot 4.2.0、PostgreSQL 18 和 Chromium。服务绑定本机环回地址，数据库使用独立测试角色，生产前端构建连接四个实际打包的后端 JAR。HTTPS 浏览器回归使用四个独立的 .localhost 主机名和测试证书，浏览器用隔离配置运行。

| 验收范围 | 实测内容 |
| --- | --- |
| T01、T02 | 四个 Java 进程从各自数据库启动。电商角色跨库访问平台库被 PostgreSQL 拒绝 |
| T03–T08 | 三角色会话、注册和入驻、审核、凭证轮换、会员和账号停用、角色隔离、有效签名及重复签名拒绝 |
| T09–T12 | 商家创建商品、消费者访问真实详情、商品下架及停止推广、广告幂等提交、审核和启动投放 |
| T14、T16、T17 | Chromium 顶层导航完成三个站点的身份同步。浏览器商品详情提交浏览事件。重复事件只入档一次。四个访客 Cookie 的域名、Secure、HttpOnly 和 SameSite 属性已核对 |
| T18–T21、T24、T25 | 同一访客的历史商品在新闻横幅、新闻侧栏和图文广告请求中精确匹配。Chromium 的两个媒体前端显示真实广告及商品跳转地址。耗尽精确商品广告预算后，召回共享标签的未浏览商品广告。单元测试核对两天半衰期、类别及标签归一化和 Jaccard 边界 |
| T27–T34 | 有效曝光入库、点击先到可入库、跨媒体事件拒绝、曝光和点击去重。CPM 按千分之一计费，CPC 并发扣减在预算上限停止，统计包含未扣款的有效点击。Chromium 实际滚动到广告、产生有效曝光、触发可信点击、跳转到商城并核对 CPC 流水 |
| T35 | 对本轮真实计费流水执行昨日账单夹具，投放商账单为 1.02 元。媒体账单受角色约束，第二次同日结算无新变更 |
| T36、T37 | 撤回后平台档案不可用，已消费的同步凭证拒绝再次使用。无 Cookie 的媒体请求走上下文匹配 |
| T38 | 停止平台测试进程后，两个媒体内容及商城商品仍可访问，广告代理返回空结果 |
| T39、T41–T48 | 统计来自事件和计费流水，测试中生成四站独立请求日志，账号拒绝、签名重放和会员审计可追踪，非管理员访问审计被拒绝。数据库故意拒绝成功审计时，会员和凭证启停存储均保持原状态，接口返回 503。两站文件日志核对相同 Trace ID，日志记录分发和计费结果 |
| T49 抽查 | 四份运行日志均未匹配测试口令和签名、密文头字段，普通会员资料响应隐藏完整凭证 |
| T50 本机部分 | 将平台日志大小阈值设为 1 KB，会员集成测试生成滚动的 gzip 归档 |

### 前端检查结果

- 四站 ESLint、生产构建通过，平台 34 项前端路由和角色检查通过。生产构建产物检查未找到演示账号、演示广告及图文 Mock 交互数据标识。

### 待执行项

本地验证尚未覆盖磁盘写满、长时间归档清理、多浏览器与移动端矩阵。T13 广告驳回、T15/T26 不同浏览器和不同兴趣的完整对照、T22/T23 全部过滤及权重组合、T49 全量脱敏扫描尚未各自单独覆盖。

## 配图来源与许可

商品照片随项目本地提供。普通商品使用对应物品或使用场景的实拍示意图，品牌商品使用对应型号的品牌公开图片或实拍。新闻配图和图文配图按主题选择，属于资料图。

[Pexels 许可](https://www.pexels.com/license/)

### 商城

每件系统商品使用独立图片，按下列来源追溯。

- 手提袋装脐橙 8 个 · [Pexels](https://www.pexels.com/photo/orange-fruits-in-close-up-photography-7288784/)
- 办公室水果盒 梨苹果柠檬 · [Pexels](https://www.pexels.com/photo/apples-and-pears-on-a-plastic-basket-9573454/)
- 周一到周五混装水果篮 · [Pexels](https://www.pexels.com/photo/overhead-shot-of-fruits-in-a-basket-9444418/)
- 晨间奶昔水果拼盘 · [Pexels](https://www.pexels.com/photo/vibrant-fresh-fruit-bowl-with-strawberries-bananas-oranges-37461742/)
- 黄柠檬甜橙共享袋 · [Pexels](https://www.pexels.com/photo/oranges-and-citrus-in-a-fruit-tray-2880415/)
- 西兰花双球装 · [Pexels](https://www.pexels.com/photo/fresh-broccoli-florets-in-a-bowl-38802703/)
- 北方家常炒丝蔬菜袋 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-vegetables-12072441/)
- 便当用玉米粒与青花菜 · [Pexels](https://www.pexels.com/photo/bowl-with-vegetables-and-corn-prepared-for-cooking-5514820/)
- 周末三口之家蔬果筐 · [Pexels](https://www.pexels.com/photo/basket-full-of-colorful-fruits-and-vegetables-11631746/)
- 坚果调手磨咖啡豆 200 克 · [Pexels](https://www.pexels.com/photo/hand-holding-bag-of-coffee-beans-16309237/)
- 家用浓缩炉深焙豆半公斤 · [Pexels](https://www.pexels.com/photo/dark-coffee-beans-19162213/)
- 柑橘香浅焙豆 150 克 · [Pexels](https://www.pexels.com/photo/close-up-of-roasted-coffee-beans-36343668/)
- 早八冷萃用咖啡豆 227 克 · [Pexels](https://www.pexels.com/photo/paper-bags-of-roasted-coffee-beans-9329115/)
- 家用冰拿铁配豆 250 克 · [Pexels](https://www.pexels.com/photo/sack-of-freshly-roasted-coffee-beans-35994486/)
- 周末客厅手冲两罐装 · [Pexels](https://www.pexels.com/photo/coffee-beans-in-jars-14838261/)
- 家庭小罐茉莉花茶 · [Pexels](https://www.pexels.com/photo/a-pile-of-loose-jasmine-tea-leaves-5988043/)
- 杂粮粥五豆包 · [Pexels](https://www.pexels.com/photo/choice-of-raw-ingredients-6187593/)
- 吐司与研磨咖啡早餐盒 · [Pexels](https://www.pexels.com/photo/bread-and-a-cup-of-coffee-on-a-plate-6189287/)
- 硅胶锅铲汤勺七件组 · [Pexels](https://www.pexels.com/photo/kitchen-cooking-utensils-photo-12292645/)
- 小份面碗配蘸料盘 · [Pexels](https://www.pexels.com/photo/variety-of-condiments-in-small-white-bowls-on-wooden-tray-34318136/)
- 釉面圆餐盘四只装 · [Pexels](https://www.pexels.com/photo/white-ceramic-plates-on-brown-wooden-table-8251788/)
- 圆角木切板加香料捣盅 · [Pexels](https://www.pexels.com/photo/a-mortar-and-pestle-over-a-wooden-board-5480235/)
- 木纹日常切板 34 厘米 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-round-wooden-chopping-boards-5908244/)
- 单人厨房马克杯勺组合 · [Pexels](https://www.pexels.com/photo/white-ceramic-mug-with-coffee-on-saucer-with-spoon-10204269/)
- 双人四碗两盘餐具组 · [Pexels](https://www.pexels.com/photo/overhead-shot-of-ceramic-plates-and-bowls-6739695/)
- 奶油白浅餐盘加木托 · [Pexels](https://www.pexels.com/photo/flat-lay-shot-of-empty-plates-6611126/)
- 厚胎陶瓷拿铁杯附碟 · [Pexels](https://www.pexels.com/photo/white-ceramic-cup-on-white-ceramic-saucer-8345127/)
- 沙发午休盖毯与布靠垫 · [Pexels](https://www.pexels.com/photo/cozy-beige-couch-with-soft-pillows-and-blanket-37544980/)
- 暖白卧室边几灯 · [Pexels](https://www.pexels.com/photo/elegant-bedside-lamp-on-wooden-table-36976767/)
- 米白单人床单被套组 · [Pexels](https://www.pexels.com/photo/white-bedsheet-and-pillow-case-12101227/)
- 床头布罩暖光灯 · [Pexels](https://www.pexels.com/photo/a-lamp-shade-and-a-clock-on-the-bedside-table-6943418/)
- 软纤维填充睡枕一对 · [Pexels](https://www.pexels.com/photo/white-pillow-and-bed-sheet-6412473/)
- 浅米素色棉被罩 · [Pexels](https://www.pexels.com/photo/white-bed-linen-and-pillows-9893931/)
- 小户型床边置物几 · [Pexels](https://www.pexels.com/photo/modern-minimalist-wooden-side-table-furniture-33000100/)
- 单人午休薄盖被 · [Pexels](https://www.pexels.com/photo/soft-beige-throw-blanket-on-couch-30350497/)
- 粉米双面布面靠枕 · [Pexels](https://www.pexels.com/photo/two-gray-and-pink-throw-pillows-931156/)
- 随手按压洗手啫喱 · [Pexels](https://www.pexels.com/photo/a-citrus-hand-liquid-soap-on-pump-bottle-4678945/)
- 洗澡后护理双瓶组 · [Pexels](https://www.pexels.com/photo/bottles-with-cosmetic-products-15569183/)
- 皂块沥水浅底小盒 · [Pexels](https://www.pexels.com/photo/a-bar-of-soap-on-a-beige-ceramic-dish-7055168/)
- 洁面泡泡泵装 2 瓶 · [Pexels](https://www.pexels.com/photo/bottles-with-pumps-with-liquid-soap-placed-on-shelf-7263030/)
- 旅行小瓶手部乳液 · [Pexels](https://www.pexels.com/photo/hand-cream-in-plastic-tubes-16678665/)
- 柔软洁面海绵三件组 · [Pexels](https://www.pexels.com/photo/assorted-beauty-blenders-on-purple-surface-7712466/)
- 通用洗手液替换包 · [Pexels](https://www.pexels.com/photo/crop-person-pouring-liquid-soap-into-glass-7262980/)
- 住店双瓶洗漱分装 · [Pexels](https://www.pexels.com/photo/silicone-travel-bottle-8533266/)
- 琥珀泵瓶浴台清洁液 · [Pexels](https://www.pexels.com/photo/brown-pump-bottle-on-a-tray-7795394/)
- 餐后灶台擦净组 · [Pexels](https://www.pexels.com/photo/kitchen-cleaning-set-10573232/)
- 水池两用起泡海绵 · [Pexels](https://www.pexels.com/photo/close-up-view-of-soap-sponge-brush-and-glass-bottle-10568482/)
- 窄柜收纳用的清洁套装 · [Pexels](https://www.pexels.com/photo/collection-of-plastic-bottles-for-cleaning-products-5218019/)
- 台面中性清洁补给包 · [Pexels](https://www.pexels.com/photo/cleaning-products-placed-on-table-in-living-room-7513103/)
- 浴室刮水刷布组合 · [Pexels](https://www.pexels.com/photo/faceless-person-removing-water-from-mirror-4239145/)
- 喷壶加桌面灰抹布套组 · [Pexels](https://www.pexels.com/photo/spray-bottle-beside-a-bottle-of-cleaning-product-4440523/)
- 软刷海绵流理台用具 · [Pexels](https://www.pexels.com/photo/clean-brush-under-faucet-9737809/)
- 双层洗碗海绵 6 片 · [Pexels](https://www.pexels.com/photo/colorful-kitchen-sponges-stacked-in-studio-40085652/)
- 水槽边沿刷洗备用组 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-person-holding-a-scrub-9475717/)
- Nintendo Switch Lite 深蓝掌机 · [Nintendo](https://www.nintendo.com/us/store/products/nintendo-switch-lite-blue/)
- Valve Steam Deck OLED 512GB 掌机 · [Valve 媒体素材](https://www.steamdeck.com/en/press)
- JBL Flip 6 无线随行音响 · [HARMAN](https://news.harman.com/releases/jbl-flip-6-bold-sound-for-every-adventure)
- Xbox Series S 白色无光驱主机 · [Pexels](https://www.pexels.com/photo/white-and-black-xbox-in-close-up-shot-12339571/)
- AirPods Pro 一代软塞无线耳机 · [Apple Newsroom](https://www.apple.com/newsroom/2019/10/apple-reveals-new-airpods-pro-available-october-30/)
- Apple iPhone 12 双镜头手机 · [Apple Newsroom](https://www.apple.com/newsroom/2020/10/apple-announces-iphone-12-and-iphone-12-mini-a-new-era-for-iphone-with-5g/)
- 浅色静音无线键鼠组合 · [Pexels](https://www.pexels.com/photo/a-white-keyboard-near-a-white-mouse-8250832/)
- 迷你键盘鼠标协作套件 · [Pexels](https://www.pexels.com/photo/minimalist-wireless-keyboard-and-mouse-setup-34030131/)
- 共享书桌无线外设组 · [Pexels](https://www.pexels.com/photo/minimalist-workspace-keyboard-and-mouse-setup-28396251/)
- 短途住店护肤分袋 · [Pexels](https://www.pexels.com/photo/cosmetic-products-in-a-quilted-bag-29864947/)
- 拉链式便携洗漱盒 · [Pexels](https://www.pexels.com/photo/hands-holding-an-open-case-18999368/)
- 通勤背包搭车枕套组 · [Pexels](https://www.pexels.com/photo/traveler-waiting-with-luggage-at-modern-airport-35421850/)
- 深色防泼水洗漱袋 · [Pexels](https://www.pexels.com/photo/flat-lay-of-pouches-and-bags-4004226/)
- 浴室可悬挂旅行袋 · [Pexels](https://www.pexels.com/photo/holiday-essentials-27685202/)
- 家庭短途旅行箱背包组 · [Pexels](https://www.pexels.com/photo/backpack-on-suitcase-on-airport-16340997/)
- 登机拉杆箱与小背包 · [Pexels](https://www.pexels.com/photo/backpacks-and-a-suitcase-on-the-ground-next-to-a-car-13945428/)
- 衣物分袋旅行整理包 · [Pexels](https://www.pexels.com/photo/a-person-packing-up-things-9185877/)
- 皮质随行小包配件组 · [Pexels](https://www.pexels.com/photo/clothes-and-sunglasses-in-an-open-suitcase-on-a-rug-8933565/)
- 海军蓝点缀晨跑鞋 · [Pexels](https://www.pexels.com/photo/studio-shot-of-a-pair-of-navy-blue-sports-shoes-19577864/)
- 训练馆轻便辅具组 · [Pexels](https://www.pexels.com/photo/photo-of-workout-essentials-8032837/)
- 小户型力量器材包 · [Pexels](https://www.pexels.com/photo/shoes-ball-and-dumbbells-12745676/)
- 卷收款防滑训练垫 · [Pexels](https://www.pexels.com/photo/yoga-and-fitness-mat-on-a-light-floor-on-a-sunny-day-training-and-workout-in-home-16143600/)
- 在家伸展与训练辅助套件 · [Pexels](https://www.pexels.com/photo/dumbbells-and-leg-weights-on-mat-in-gym-4959808/)
- 地垫跳绳双哑铃套组 · [Pexels](https://www.pexels.com/photo/equipment-for-exercise-on-the-floor-6339715/)
- 小区健身垫器材组合 · [Pexels](https://www.pexels.com/photo/a-rolled-yoga-mat-6193815/)
- 草地热身用白绿运动鞋 · [Pexels](https://www.pexels.com/photo/white-running-shoes-on-green-grass-at-sunset-29499910/)
- 轻量训练跳绳手铃盒 · [Pexels](https://www.pexels.com/photo/photo-of-workout-essentials-8033017/)
- 近郊观鸟小型双筒镜 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-binoculars-5537640/)
- 折叠椅旁的热饮保温壶 · [Pexels](https://www.pexels.com/photo/stainless-steel-thermos-on-pebble-stones-outdoors-35725253/)
- 野餐挂钩营灯及小炊具 · [Pexels](https://www.pexels.com/photo/close-up-of-camping-equipment-17582671/)
- 河堤两人帐篷双折叠椅 · [Pexels](https://www.pexels.com/photo/camping-tent-placed-on-grass-near-calm-lake-in-sunny-day-6271714/)
- 帐门便携灯 · [Pexels](https://www.pexels.com/photo/vintage-lantern-in-tent-entrance-16945270/)
- 石径短线徒步双肩背袋 · [Pexels](https://www.pexels.com/photo/gray-and-red-hiking-backpack-1178525/)
- 棉纱多色通勤短袖组合 · [Pexels](https://www.pexels.com/photo/colorful-t-shirt-selection-close-up-display-34975075/)
- 秋季厚线圆领针织衫 · [Pexels](https://www.pexels.com/photo/folded-knitted-sweaters-5464589/)
- 宽松细线针织套衫 · [Pexels](https://www.pexels.com/photo/close-up-photo-of-folded-knitted-sweaters-5603269/)
- 基础白棉短袖两件装 · [Pexels](https://www.pexels.com/photo/white-t-shirt-on-white-surface-12039633/)
- 深蓝无破洞日常牛仔裤 · [Pexels](https://www.pexels.com/photo/folded-denim-jeans-4109797/)
- 夹层轻暖长袖针织衣 · [Pexels](https://www.pexels.com/photo/stack-of-knitted-sweaters-on-white-surface-5704187/)
- 测绘铅笔和刻度尺练习组 · [Pexels](https://www.pexels.com/photo/set-of-stationery-on-white-table-5748809/)
- 共享工位办公文具盒 · [Pexels](https://www.pexels.com/photo/organized-office-supplies-on-wooden-desk-38840590/)
- 书包分袋开学文具 · [Pexels](https://www.pexels.com/photo/photo-of-office-supplies-6193095/)
- A5 横线便携记录组 · [Pexels](https://www.pexels.com/photo/office-supplies-and-notebook-on-desk-6368842/)
- 儿童手账彩铅加画线尺 · [Pexels](https://www.pexels.com/photo/colored-pencils-on-the-table-5445607/)
- 黑纸贴票记录册 · [Pexels](https://www.pexels.com/photo/black-journal-on-white-surface-7956724/)
- 双猫错层抓柱休息架 · [Yaheetech](https://www.chewy.com/yaheetech-multi-level-645-in-cat-tree/dp/351956)
- 软编绳室内互动玩具 · [Meowy Janes](https://meowyjanes.com/products/braided-rope-with-catnip/)
- 猫用低边宽口食盆 · [Catit](https://www.catit.com/products/feeders-dishes/pixi-feeding-dishes/)
- 带厚底猫爪麻绳柱 · [TRIXIE](https://www.trixie.de/en/cat/cat-trees-cat-furniture/scratching-mats-scratching-posts/scratching-post-1001435877-1001450578)
- 小户型悬挂玩具猫架 · [PawHut](https://www.diy.com/departments/pawhut-cat-tree-scratching-post-activity-centre-climber-hanging-ball-beige/5055974801400_BQ.prd)
- 带猫窝与抓柱的躲藏屋 · [TRIXIE](https://www.chewy.com/trixie-falco-scratching-post-cat/dp/248203)
- 静听轻量头戴式无线耳机 · [Pexels](https://www.pexels.com/photo/black-over-ear-wireless-bluetooth-headphones-33034333/)
- 远行城市通勤双肩包 · [Pexels](https://www.pexels.com/photo/black-backpack-on-brown-wooden-platform-3964861/)
- 留白可调亮度桌面灯 · [Pexels](https://www.pexels.com/photo/adjustable-desk-lamp-on-a-wooden-stool-7193653/)
- 漫步系带网面日常鞋 · [Pexels](https://www.pexels.com/photo/urban-sneakers-pair-for-comfortable-training-1456737/)
- 日常 260 mL 带把陶瓷杯 · [Pexels](https://www.pexels.com/photo/mug-with-handle-20843712/)

### 商城新增商品


- 红富士苹果四枚装 · [Pexels](https://www.pexels.com/photo/selective-focus-photography-of-apple-fruits-1352243/)
- 菠萝苹果双果箱 · [Pexels](https://www.pexels.com/photo/fresh-pineapples-and-apples-in-market-display-30741639/)
- 草莓蓝莓鲜果盒 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-strawberries-and-blueberries-9429194/)
- 牛油果奇异果苹果组 · [Pexels](https://www.pexels.com/photo/an-avocado-an-apple-and-a-kiwi-on-a-cutting-board-15167182/)
- 桃子青奇异果果篮 · [Pexels](https://www.pexels.com/photo/plums-kiwi-and-peaches-on-market-13643025/)
- 鲜绿芦笋250克 · [Pexels](https://www.pexels.com/photo/fresh-asparagus-on-plate-11509883/)
- 厚肉青椒500克 · [Pexels](https://www.pexels.com/photo/close-up-of-a-lot-of-green-peppers-15429116/)
- 板栗南瓜整只 · [Pexels](https://www.pexels.com/photo/orange-pumpkin-beside-green-vegetable-5677304/)
- 原切肋眼牛排 · [Pexels](https://www.pexels.com/photo/fresh-raw-ribeye-beef-on-cutting-board-33157191/)
- 去皮鸡胸肉500克 · [Pexels](https://www.pexels.com/photo/close-up-photo-of-a-raw-chicken-meat-6107734/)
- 鲜切三文鱼排 · [Pexels](https://www.pexels.com/photo/fresh-salmon-steaks-placed-in-store-7451966/)
- 带壳鲜虾400克 · [Pexels](https://www.pexels.com/photo/fresh-raw-shrimp-on-ice-at-seafood-market-33653815/)
- 早餐鲜鸡蛋六枚 · [Pexels](https://www.pexels.com/photo/brown-eggs-on-white-egg-carton-6495853/)
- 冷藏北豆腐 · [Pexels](https://www.pexels.com/photo/tofu-sliced-in-cubes-on-plate-6805775/)
- 燕麦糙米扁豆分装 · [Pexels](https://www.pexels.com/photo/bowls-of-rice-lentils-and-oats-4224269/)
- 干鹰嘴豆400克 · [Pexels](https://www.pexels.com/photo/jar-of-dried-chickpeas-on-a-linen-cloth-5420618/)
- 常温意式干面组合 · [Pexels](https://www.pexels.com/photo/jars-of-dry-pasta-and-noodles-4132495/)
- 瓶装橄榄油500毫升 · [Pexels](https://www.pexels.com/photo/bottle-of-olive-oil-9814631/)
- 橄榄油香醋双瓶组 · [Pexels](https://www.pexels.com/photo/bottles-of-olive-oil-and-balsamic-vinegar-11733645/)
- 厨房香辛料小罐组 · [Pexels](https://www.pexels.com/photo/variety-of-spices-and-condiments-in-vietnam-34041409/)
- 原味早餐粗粮包 · [Pexels](https://www.pexels.com/photo/close-up-of-a-mix-of-rice-oats-and-cereal-8964268/)
- 巧克力碎曲奇 · [Pexels](https://www.pexels.com/photo/sweet-cookies-with-chocolate-20653555/)
- 坚果谷物早餐饼 · [Pexels](https://www.pexels.com/photo/cereal-cookies-with-nuts-18948497/)
- 原味薄脆玉米片 · [Pexels](https://www.pexels.com/photo/corn-chips-on-white-plate-4964099/)
- 水果软糖分享袋 · [Pexels](https://www.pexels.com/photo/close-up-photo-of-mixed-gummy-candies-7635205/)
- 奶香爆米花 · [Pexels](https://www.pexels.com/photo/chips-and-popcorn-in-close-up-view-19964399/)
- 巧克力坚果小食 · [Pexels](https://www.pexels.com/photo/assorted-chocolate-mixed-snacks-close-up-35026456/)
- 莓果点心小盒 · [Pexels](https://www.pexels.com/photo/raspberry-on-cookie-1009841/)
- 玻璃瓶橙汁300毫升 · [Pexels](https://www.pexels.com/photo/orange-juice-bottle-on-light-blue-surface-8750912/)
- 原味气泡水六瓶 · [Pexels](https://www.pexels.com/photo/bottle-of-carbonated-water-15763942/)
- 即饮瓶装茶 · [Pexels](https://www.pexels.com/photo/a-close-up-shot-of-a-bottled-tea-5305425/)
- 罐装汽水330毫升 · [Pexels](https://www.pexels.com/photo/cola-drink-in-a-can-12851551/)
- 便携椰子水 · [Pexels](https://www.pexels.com/photo/coconut-water-3735634/)
- 粉红柠檬饮 · [Pexels](https://www.pexels.com/photo/bottle-of-pink-lemonade-13599791/)
- 柑橘调饮三杯组 · [Pexels](https://www.pexels.com/photo/three-glasses-of-different-drinks-with-lime-and-lemon-27525419/)
- 冷饮咖啡饮水组合 · [Pexels](https://www.pexels.com/photo/cup-of-coffee-and-a-bottle-of-water-25216812/)
- 不锈钢双耳炖锅 · [Pexels](https://www.pexels.com/photo/stainless-steel-pots-on-a-stove-13533551/)
- 软头硅胶翻拌铲 · [Pexels](https://www.pexels.com/photo/silicone-spatula-on-a-kitchen-drawer-3722564/)
- 厨房干粮玻璃罐 · [Pexels](https://www.pexels.com/photo/food-in-glass-jars-in-kitchen-10568355/)
- 花面茶壶茶杯组 · [Pexels](https://www.pexels.com/photo/teapot-and-a-ceramic-cup-with-tea-on-a-white-surface-8104284/)
- 釉面碗盘竹筷组合 · [Pexels](https://www.pexels.com/photo/ceramic-plates-and-cups-with-chopsticks-8903362/)
- 深色陶碗竹筷组合 · [Pexels](https://www.pexels.com/photo/chopsticks-leaning-on-ceramic-bowl-20755395/)
- 手作纹理点心碟 · [Pexels](https://www.pexels.com/photo/colorful-handmade-plates-17904851/)
- 透明高脚冷饮杯 · [Pexels](https://www.pexels.com/photo/clear-wine-glass-with-ice-4667151/)
- 卧室布面靠枕 · [Pexels](https://www.pexels.com/photo/white-throw-pillow-on-a-chair-6312041/)
- 木脚休闲单人椅 · [Pexels](https://www.pexels.com/photo/a-wooden-armchair-on-white-floor-11112742/)
- 白墙相框组合 · [Pexels](https://www.pexels.com/photo/picture-frames-mounted-on-the-white-wall-5002396/)
- 白面简约挂钟 · [Pexels](https://www.pexels.com/photo/white-round-analog-wall-clock-6616845/)
- 浴室镀铬毛巾杆 · [Pexels](https://www.pexels.com/photo/minimalist-white-towel-on-chrome-towel-rack-36807300/)
- 彩色柔棉浴巾 · [Pexels](https://www.pexels.com/photo/colorful-bath-towels-8535619/)
- 落地多杆晾巾架 · [Pexels](https://www.pexels.com/photo/close-up-of-wooden-and-metal-laundry-drying-rack-34005937/)
- 卷叠纯色面巾 · [Pexels](https://www.pexels.com/photo/white-towels-on-white-table-7691101/)
- 圆口藤编脏衣篓 · [Pexels](https://www.pexels.com/photo/stylish-woven-laundry-basket-in-modern-interior-31390649/)
- 套叠收纳篮 · [Pexels](https://www.pexels.com/photo/empty-wicker-baskets-21550127/)
- 透明塑料收纳箱 · [Pexels](https://www.pexels.com/photo/organized-storage-room-with-plastic-containers-and-shelves-36946571/)
- 黑色轻薄衣架十只 · [Pexels](https://www.pexels.com/photo/black-plastic-hangers-3312030/)
- 窄形金属衣架 · [Pexels](https://www.pexels.com/photo/empty-metal-hangers-on-rod-2364259/)
- 开放式落地挂衣杆 · [Pexels](https://www.pexels.com/photo/hangers-on-a-clothes-rack-11433151/)
- 换季棉被收纳袋 · [Pexels](https://www.pexels.com/photo/bags-with-a-bed-linen-sticking-out-from-the-inside-10554836/)
- 木质桌面整理架 · [Pexels](https://www.pexels.com/photo/elegant-wooden-desk-organizer-with-clock-31512989/)
- 长柄马桶刷 · [Pexels](https://www.pexels.com/photo/crop-person-cleaning-toilet-bowl-with-toilet-brush-4239088/)
- 防风晾晒衣夹 · [Pexels](https://www.pexels.com/photo/close-up-of-a-clothespin-on-a-clothesline-17389045/)
- 台面去污清洁刷 · [Pexels](https://www.pexels.com/photo/hands-holding-cleaning-product-and-brush-10557899/)
- 桌面纤维擦拭巾 · [Pexels](https://www.pexels.com/photo/a-person-cleaning-the-table-with-cleaning-cloth-4440608/)
- 家用地板湿拖工具 · [Pexels](https://www.pexels.com/photo/two-mops-leaning-on-a-wall-24709782/)
- 瓶装洗衣清洁液 · [Pexels](https://www.pexels.com/photo/crop-person-with-detergent-in-studio-5217911/)
- 洗涤清洁液配手套 · [Pexels](https://www.pexels.com/photo/close-up-of-male-hands-in-latex-gloves-for-washing-dishes-10573242/)
- 便携防晒乳 · [Pexels](https://www.pexels.com/photo/a-bottle-with-sunscreen-16615430/)
- 粉瓶日常身体乳 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-a-lotion-bottle-on-pink-surface-8533228/)
- 洗手皂与护理小瓶 · [Pexels](https://www.pexels.com/photo/soap-and-skincare-products-on-a-white-surface-6690916/)
- 豆沙唇妆眼妆组合 · [Pexels](https://www.pexels.com/photo/nyx-lipstick-beside-eye-shadow-palette-234220/)
- 睫毛刷与眼妆刷具 · [Pexels](https://www.pexels.com/photo/large-palette-of-eye-mascaras-and-brushes-21308536/)
- 黑盘分格化妆配件 · [Pexels](https://www.pexels.com/photo/makeup-kit-on-black-tray-4938196/)
- 便携补水喷雾 · [Pexels](https://www.pexels.com/photo/bottle-of-cosmetics-14149696/)
- 随身轻便补妆套件 · [Pexels](https://www.pexels.com/photo/elegant-makeup-and-accessories-flat-lay-37575397/)
- 黑色真无线入耳耳机 · [Pexels](https://www.pexels.com/photo/black-wireless-earbuds-8720826/)
- 轻薄便携移动电源 · [Pexels](https://www.pexels.com/photo/smartphone-charging-with-portable-power-bank-37475677/)
- 桌面无线充电底座 · [Pexels](https://www.pexels.com/photo/a-smartphone-charging-on-a-wireless-charger-7742588/)
- 加固接口数据线 · [Pexels](https://www.pexels.com/photo/close-up-photo-of-usb-cable-4219868/)
- 拍摄手机三脚架 · [Pexels](https://www.pexels.com/photo/smartphone-on-tripod-stand-3042453/)
- 办公白色手机托架 · [Pexels](https://www.pexels.com/photo/a-mobile-phone-on-a-white-holder-14541008/)
- 银色桌面录音麦克风 · [Pexels](https://www.pexels.com/photo/silver-microphone-and-headphone-on-a-white-table-6919947/)
- 黑色桌面扬声器 · [Pexels](https://www.pexels.com/photo/rectangular-black-speaker-on-white-wooden-surface-374753/)
- 不锈钢电热水壶 · [Pexels](https://www.pexels.com/photo/gray-metal-electric-kettle-near-sliced-vegetables-1370084/)
- 台面式空气炸锅 · [Pexels](https://www.pexels.com/photo/modern-kitchen-with-air-fryer-and-toaster-29461935/)
- 手持蒸汽挂烫机 · [Pexels](https://www.pexels.com/photo/handheld-steamer-emitting-vapor-against-blue-background-30238395/)
- 家用地板吸尘器 · [Pexels](https://www.pexels.com/photo/red-and-black-vacuum-in-close-up-shot-9462141/)
- 黄色便携桌面风扇 · [Pexels](https://www.pexels.com/photo/yellow-and-black-portable-fan-4112726/)
- 小容量家用电饭煲 · [Philips](https://acc.philips.co.uk/c-p/HD4738_40/rice-cooker)
- 家用滴滤咖啡机 · [Pexels](https://www.pexels.com/photo/tea-and-coffeemaker-18071814/)
- 蓝色双槽烤面包机 · [Pexels](https://www.pexels.com/photo/blue-kettle-and-toaster-15206538/)
- 棕色通勤轻外套 · [Pexels](https://www.pexels.com/photo/jacket-and-bag-on-rack-18335270/)
- 黑色翻领皮质夹克 · [Pexels](https://www.pexels.com/photo/black-leather-jacket-on-hangers-in-closet-37595197/)
- 扣门襟针织开衫 · [Pexels](https://www.pexels.com/photo/an-assortment-of-cardigan-sweaters-9603625/)
- 白色基础长袖衬衫 · [Pexels](https://www.pexels.com/photo/white-long-sleeves-shirts-on-brown-wooden-clothes-hanger-3735641/)
- 休闲及膝宽松短裤 · [UNIQLO](https://www.uniqlo.com/us/en/products/E482758-000/00?colorDisplayCode=09&sizeDisplayCode=004)
- 轻薄立领防风衣 · [Pexels](https://www.pexels.com/photo/ovrnigtr-windbreaker-jacket-hanging-in-a-open-car-hood-21820213/)
- 水洗蓝直筒牛仔裤 · [Pexels](https://www.pexels.com/photo/jeans-hanging-in-a-clothing-store-17139455/)
- 黑色日常皮质腰带 · [Pexels](https://www.pexels.com/photo/person-in-white-button-up-shirt-holding-black-leather-belt-4622417/)
- 黑色双带皮面凉鞋 · [Pexels](https://www.pexels.com/photo/black-leather-sandals-26965812/)
- 日常短筒皮靴 · [Pexels](https://www.pexels.com/photo/stylish-leather-boots-on-minimalist-display-35654956/)
- 黑色平底乐福鞋 · [Pexels](https://www.pexels.com/photo/elegant-classic-black-leather-loafers-31129832/)
- 通勤手提包与便鞋搭配 · [Pexels](https://www.pexels.com/photo/stylish-loafers-and-handbag-display-37545569/)
- 简约女款浅口鞋 · [Pexels](https://www.pexels.com/photo/close-up-of-woman-shoes-15127353/)
- 遮阳帽与深色太阳镜 · [Pexels](https://www.pexels.com/photo/sunglasses-and-a-hat-3030690/)
- 亮黄防水高筒雨鞋 · [Pexels](https://www.pexels.com/photo/bright-yellow-rain-boots-in-forest-setting-37651662/)
- 黑绿配色软壳旅行包 · [Pexels](https://www.pexels.com/photo/black-and-green-luggage-bag-on-brown-carpet-7368191/)
- 短途旅行箱与背包 · [Pexels](https://www.pexels.com/photo/backpack-on-top-of-a-suitcase-14086288/)
- 圆筒拉链健身包 · [Pexels](https://www.pexels.com/photo/a-hershel-duffel-bag-9582664/)
- 分仓摄影背袋 · [Pexels](https://www.pexels.com/photo/a-gimble-packed-in-a-backpack-17492005/)
- 复古方形短途手提箱 · [Pexels](https://www.pexels.com/photo/vintage-suitcase-with-travel-essentials-38744270/)
- 行李箱衣物收纳组 · [Pexels](https://www.pexels.com/photo/neatly-packed-open-suitcase-photo-8276910/)
- 棕色皮面手拎包 · [Pexels](https://www.pexels.com/photo/elegant-brown-leather-handbag-and-sandals-close-up-31450726/)
- 大容量手提行李袋 · [Pexels](https://www.pexels.com/photo/person-carrying-a-duffel-bag-8412790/)
- 彩色家用哑铃组合 · [Pexels](https://www.pexels.com/photo/close-up-of-colorful-dumbbells-16567046/)
- 训练拳套配件组 · [Pexels](https://www.pexels.com/photo/boxing-gloves-and-equipment-9545919/)
- 宽柄居家壶铃 · [Pexels](https://www.pexels.com/photo/kettlebell-and-black-dumbbell-on-the-floor-6296103/)
- 跳绳配轻哑铃 · [Pexels](https://www.pexels.com/photo/red-dumbbells-beside-skipping-ropes-on-floor-6339721/)
- 家庭草地活动球组 · [Pexels](https://www.pexels.com/photo/sports-equipment-on-grass-5184714/)
- 防滑双轮健腹轮 · [Pexels](https://www.pexels.com/photo/ab-roller-and-black-dumbbells-on-yoga-mat-8033019/)
- 地面热身器材组 · [Pexels](https://www.pexels.com/photo/fitness-and-workout-equipment-on-the-floor-11513151/)
- 红白训练拳套 · [Pexels](https://www.pexels.com/photo/hanging-red-boxing-gloves-10689272/)
- 红黑户外折叠椅 · [Pexels](https://www.pexels.com/photo/a-red-and-black-camping-chair-on-green-grass-field-7348926/)
- 便携双筒望远镜 · [Pexels](https://www.pexels.com/photo/black-binocular-on-round-device-63901/)
- 周末露营双人帐 · [Pexels](https://www.pexels.com/photo/black-and-red-camping-tent-14287/)
- 短程登山多袋背包 · [Pexels](https://www.pexels.com/photo/a-backpack-on-a-wooden-pallet-16359264/)
- 短途引火工具组 · [Decathlon](https://www.decathlon.co.uk/p/mp/exotac-nanospark-spark-lighter-with-tinder-capsule/a4a0d39c-90ff-4b4c-af8e-09bda5371c78/c20?modal=newsletter)
- 营位厨具分装套装 · [Pexels](https://www.pexels.com/photo/essential-camping-gear-inside-a-tent-31442974/)
- 蓝柄办公剪刀 · [Pexels](https://www.pexels.com/photo/blue-scissors-1117542/)
- 黑色记号笔四支 · [Pexels](https://www.pexels.com/photo/black-marker-pen-on-blue-surface-8123799/)
- 月周计划本与笔 · [Pexels](https://www.pexels.com/photo/a-2021-planner-and-a-pen-6446236/)
- 计算器与回形针组合 · [Pexels](https://www.pexels.com/photo/creative-workspace-with-paperclips-and-calculator-37217748/)
- 彩色索引便签 · [Pexels](https://www.pexels.com/photo/sticky-notes-and-school-supplies-6192519/)
- 透明绘图三角尺 · [Pexels](https://www.pexels.com/photo/a-setsquare-on-a-green-background-9743162/)
- 分格文具盘组合 · [Pexels](https://www.pexels.com/photo/a-flatlay-office-stationery-materials-on-organizers-7054730/)
- 便携读书笔记组 · [Pexels](https://www.pexels.com/photo/paper-notebook-on-wooden-desk-15422290/)
- 小型犬透气携带包 · [Petmate](https://www.petmate.com/products/petmate-soft-sided-kennel-cab)
- 户外遛犬牵引绳 · [Ruffwear](https://ruffwear.com/products/knot-a-leash)
- 小型犬胸背带 · [Ruffwear](https://ruffwear.com/products/hi-and-light-dog-harness)
- 可拆洗宠物垫 · [Petmate](https://www.petmate.com/products/snoozzy-natural-quilted-kennel-mat)
- 宽口宠物食碗 · [Petmate](https://www.petmate.com/products/petmate-stainless-steel-bowl)
- 便携宠物饮水瓶 · [PETKIT](https://vmidirectph.com/products/pet-water-bottle-portable-dispenser-eversweet)
- 室内互动宠物弹力球 · [KONG](https://www.kongcompany.com/kong-ball-w-hole/)
- 犬猫暖绒休息垫 · [Petmate](https://www.petmate.com/products/snoozzy-round-shearling-bolster-dog-bed)
- 白色棉连体衣 · [Gerber Childrenswear](https://www.gerberchildrenswear.com/products/3-white-long-sleeve-onesies-bodysuits)
- 婴儿软底学步鞋 · [Pexels](https://www.pexels.com/photo/baby-s-pink-flats-982189/)
- 婴儿安抚奶嘴 · [Philips Avent](https://www.usa.philips.com/c-p/SCF087_24/pacifier-ultra-air)
- 宝宝衣物软鞋组 · [Pexels](https://www.pexels.com/photo/composition-of-baby-clothes-and-shoes-on-wooden-floor-3932934/)
- 婴儿棉袜小帽组 · [Pexels](https://www.pexels.com/photo/socks-and-bonnets-on-white-surface-7566261/)
- 便携宽口喂养瓶 · [Philips Avent](https://www.philips.co.uk/c-p/SCY900_01/natural-response-baby-bottle)
- 奶嘴与柔软玩具组 · [Pexels](https://www.pexels.com/photo/close-up-of-a-pacifier-with-a-toy-4964276/)
- 木制小火车 · [Pexels](https://www.pexels.com/photo/charming-wooden-toy-train-on-white-surface-32721240/)
- 彩色套圈积木 · [Pexels](https://www.pexels.com/photo/stacked-wooden-toy-rings-6693309/)
- 坐姿布面泰迪熊 · [Pexels](https://www.pexels.com/photo/teddy-bears-sitting-on-a-white-surface-7946392/)
- 家庭木方叠高桌游 · [Pexels](https://www.pexels.com/photo/tower-game-with-wooden-blocks-4399406/)
- 动物木质拼摆组 · [Pexels](https://www.pexels.com/photo/animal-wooden-toys-4309155/)
- 卡车主题拼图组合 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-a-toy-truck-and-jigsaw-puzzles-9227230/)
- 彩色启蒙形状板 · [Pexels](https://www.pexels.com/photo/colorful-educational-toy-on-a-wooden-surface-6692956/)
- 环形玩具铁轨组 · [Pexels](https://www.pexels.com/photo/a-toy-train-track-15250000/)
- 纸质书阅读组合 · [Pexels](https://www.pexels.com/photo/stack-of-books-16055219/)
- 厚册精装阅读集 · [Pexels](https://www.pexels.com/photo/a-stack-of-thick-books-on-white-surface-13745412/)
- 绘图与读书札记套册 · [Pexels](https://www.pexels.com/photo/notebooks-and-journals-in-stack-7718857/)
- 家庭书架读物组合 · [Pexels](https://www.pexels.com/photo/stacked-books-on-shelves-7116591/)
- 便携短篇纸书组合 · [Pexels](https://www.pexels.com/photo/colorful-stack-of-hardcover-books-on-dark-background-31881618/)
- 周末长文阅读三册 · [Pexels](https://www.pexels.com/photo/stack-of-books-on-the-table-10658554/)
- 个人文库书籍组合 · [Pexels](https://www.pexels.com/photo/stacked-books-2228587/)
- 手持无绳电钻 · [Pexels](https://www.pexels.com/photo/close-up-shot-of-a-cordless-hand-drill-8811529/)
- 家用钳锤套件 · [Pexels](https://www.pexels.com/photo/hammer-pincers-and-screw-15360461/)
- 常用螺钉混合盒 · [Pexels](https://www.pexels.com/photo/screw-set-on-wooden-surface-4792482/)
- 卷尺与锉刀套件 · [Pexels](https://www.pexels.com/photo/construction-tools-for-construction-upoven-rasp-knife-tape-measure-17419779/)
- 墙面补涂修边组 · [Pexels](https://www.pexels.com/photo/paintbrushes-hammer-knife-and-accessories-5482149/)
- 壁挂工具整理组 · [Pexels](https://www.pexels.com/photo/set-of-professional-tools-on-wall-5973878/)
- 木工划线手工具组 · [Pexels](https://www.pexels.com/photo/carpentry-tools-on-a-pink-surface-9131069/)
- 陶盆多肉 · [Pexels](https://www.pexels.com/photo/green-succulent-plants-on-brown-clay-pot-4503823/)
- 轻巧修枝剪 · [Pexels](https://www.pexels.com/photo/a-person-holding-garden-scissors-8279721/)
- 浅蓝细嘴浇水壶 · [Pexels](https://www.pexels.com/photo/pastel-blue-watering-can-9707353/)
- 育苗小铲与花盆 · [Pexels](https://www.pexels.com/photo/pot-plant-with-seedling-and-gardening-shovel-4369571/)
- 多肉养护工具组 · [Pexels](https://www.pexels.com/photo/potted-succulents-with-gardening-instruments-in-garden-6231752/)
- 浅釉陶盆室内绿植 · [Pexels](https://www.pexels.com/photo/minimalist-indoor-plant-in-ceramic-pot-37726236/)
- 防泥园艺手套 · [Pexels](https://www.pexels.com/photo/gardening-gloves-and-tools-11397558/)
- 浅色陶质小花盆 · [Pexels](https://www.pexels.com/photo/green-plant-in-ceramic-pots-5830839/)
- 仪表台手机支架 · [Pexels](https://www.pexels.com/photo/close-up-of-a-magnetic-phone-holder-13536013/)
- 车载充电配件组 · [Pexels](https://www.pexels.com/photo/a-smartphone-charging-in-a-car-27138953/)
- 后视镜悬挂香片 · [Pexels](https://www.pexels.com/photo/air-fresheners-in-car-14999946/)
- 车身细绒清洁布 · [Pexels](https://www.pexels.com/photo/close-up-of-a-cloth-on-a-car-14231672/)
- 轮毂边缘清洁工具 · [Pexels](https://www.pexels.com/photo/a-close-up-shot-of-a-person-brushing-the-wheel-of-a-car-6872147/)
- 车辆外饰擦拭组 · [Pexels](https://www.pexels.com/photo/crop-person-wiping-modern-car-panel-4218867/)
- 纸包香氛蜡烛 · [Pexels](https://www.pexels.com/photo/wrapped-candle-on-white-table-5854428/)
- 复古干花小束 · [Pexels](https://www.pexels.com/photo/beautifully-wrapped-dried-flower-bouquets-in-basket-31044545/)
- 方礼盒与手写贺卡 · [Pexels](https://www.pexels.com/photo/close-up-photo-of-gift-boxes-with-greeting-card-264771/)
- 牛皮纸礼物包装 · [Pexels](https://www.pexels.com/photo/person-wrapping-a-gift-3927225/)
- 干花蜡烛陈设组 · [Pexels](https://www.pexels.com/photo/dried-flowers-by-scented-candle-15956083/)
- 礼盒防碰纸丝 · [Pexels](https://www.pexels.com/photo/pile-of-gifting-shredded-paper-as-background-6331088/)
- 节日方盒香氛礼 · [Pexels](https://www.pexels.com/photo/a-gift-beside-a-candle-6079747/)
- 多尺寸彩纸礼盒 · [Pexels](https://www.pexels.com/photo/elegant-gift-boxes-wrapped-in-stylish-paper-29873592/)

### 新闻配图

现行新闻版在 `news-media/client/public/report-photos/` 保存 103 张独立资料图。每篇稿件对应一张图，映射见[新闻种子数据](../news-media/server/src/main/resources/data.sql)的现行报道部分。文件名 `pexels-编号.jpg` 对应 Pexels 同编号的照片页面，例如末班地铁报道使用下方的站台照片。图片用于说明报道主题，内容中的事件和采访是虚构的。

- [Subway train arriving at a modern metro station](https://www.pexels.com/photo/subway-train-arriving-at-a-modern-metro-station-37614389/)
- [People in Office Working on Laptop](https://www.pexels.com/photo/people-in-office-working-on-laptop-4623351/)
- [Elegant Japanese Bento Box Meal Setting](https://www.pexels.com/photo/elegant-japanese-bento-box-meal-setting-35211808/)
- [Cozy Istanbul Bookstore Interior with Shelves](https://www.pexels.com/photo/cozy-istanbul-bookstore-interior-with-shelves-29192398/)
- [Pedestrians Crossing Street in City](https://www.pexels.com/photo/pedestrians-crossing-street-in-city-26584108/)
- [Chair Beside Book Shelves](https://www.pexels.com/photo/chair-beside-book-shelves-2041540/)
- [Bike Lane Beside a City Road](https://www.pexels.com/photo/bike-lane-beside-a-city-road-9732021/)
- [Fresh Espresso with Coffee Beans Spill](https://www.pexels.com/photo/fresh-espresso-with-coffee-beans-spill-28650254/)
- [Vegetables on Street Market](https://www.pexels.com/photo/vegetables-on-street-market-18611041/)
- [Peaceful Tree-lined Pathway in Green Park](https://www.pexels.com/photo/peaceful-tree-lined-pathway-in-green-park-37021174/)

### 图文配图

现行社媒帖子的独立资料图保存在 `social-media/client/public/post-photos/`，配图对应关系见[社媒种子数据](../social-media/server/src/main/resources/data.sql)的配图部分。文件名 `pexels-编号.jpg` 可通过 Pexels 的 `/photo/编号/` 查到原照片。

- [Urban Metro Station in Vietnam with Train](https://www.pexels.com/photo/urban-metro-station-in-vietnam-with-train-30095947/)
- [Peaceful Green Park Pathway in Summer](https://www.pexels.com/photo/peaceful-green-park-pathway-in-summer-33368942/)
- [Man Working on Computer at Desk in Office](https://www.pexels.com/photo/man-working-on-computer-at-desk-in-office-19747867/)
- [Anonymous person with coffee cup and croissant before breakfast at home](https://www.pexels.com/photo/anonymous-person-with-coffee-cup-and-croissant-before-breakfast-at-home-5749100/)
- [City Street with Pedestrian and Urban Traffic](https://www.pexels.com/photo/city-street-with-pedestrian-and-urban-traffic-34991526/)
- [Cyclist Riding a Bicycle down a Bicycle Lane in a City](https://www.pexels.com/photo/cyclist-riding-a-bicycle-down-a-bicycle-lane-in-a-city-19089365/)
- [Person Selecting Fresh Produce in Grocery Store](https://www.pexels.com/photo/person-selecting-fresh-produce-in-grocery-store-33784467/)
- [Traditional Japanese Bento Box on Wooden Table](https://www.pexels.com/photo/traditional-japanese-bento-box-on-wooden-table-35211806/)
- [Close-up of Clothes on Hangers in a Wardrobe](https://www.pexels.com/photo/close-up-of-clothes-on-hangers-in-a-wardrobe-17068644/)
- [Woman in Sportswear Exercising Outside](https://www.pexels.com/photo/woman-in-sportswear-exercising-outside-20500858/)
- [A Cute Cat Lying Near the Window](https://www.pexels.com/photo/a-cute-cat-lying-near-the-window-5780650/)
- [Vast Modern Bookstore Interior with Readers](https://www.pexels.com/photo/vast-modern-bookstore-interior-with-readers-36442029/)
- [Books in a Bookstore](https://www.pexels.com/photo/books-in-a-bookstore-20837727/)
- [A White Tent on Green Grass Field with Chairs](https://www.pexels.com/photo/a-white-tent-on-green-grass-field-with-chairs-12998098/)

预留位置配置及授权读取流程详见 [媒体广告位流程](media-ad-positions.md)。
