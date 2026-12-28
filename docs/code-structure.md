# 代码职责与清理说明

四个站点各自维护前后端和数据库；跨站点的广告 SDK、媒体广告组件及接入流程放在共享目录。站点的账号、商品、内容等业务仍由本站处理。

商城运营后台仅保留商品与分类标签管理，`CatalogSyncService` 向广告平台同步商品展示资料和上下架状态。平台 `ProductsPage` / `useAdvertiserProducts` 提供选择商品创建广告的入口，`AdsPage` / `AdEditor` 负责广告编辑、确认送审及投放。平台商品目录由 `ProductCatalogController` / `ProductCatalogService` / `ProductCatalogDao` 及 `ProductRequests` 负责，限定会员、站点和商品归属；`AdService` 负责广告生命周期，创建广告时在同一事务内调用商品关联，以 `site_products.bound_at` 保存关联，取消表单不写入关联。旧商城广告表保留历史，原提交接口显式返回 410，未再使用的商城提交页面、提交服务及 DAO 已移除。

| 目录 / 文件 | 职责 |
| --- | --- |
| 各站 `client/src/api` | HTTP 调用、请求与响应转换 |
| 各站 `client/src/hooks` | 加载状态、交互状态及请求生命周期 |
| 各站 `client/src/features` | 按业务划分的页面和组件 |
| 平台 `features/slots/SlotsPage`、`SlotEditor` | 广告位列表与编辑；本站连接恢复只在广告位页面处理 |
| 平台 `features/interests/InterestsPage`、`InterestSummary`、`InterestDetails` | 兴趣档案列表、摘要、详情和维护操作 |
| 平台 `components/BusinessList`、`BusinessDialog`、`hooks/useBusinessFilters` | 跨业务复用的筛选、分页、弹窗和列表筛选状态，不含具体业务分支 |
| 平台 `styles.css` / `styles/` | 统一样式入口；基础控件、控制台布局、工作台、业务列表和通用弹窗分别维护；广告位编辑样式位于 `features/slots/slots.css` |
| 商城 `features/catalog/Catalog` | 加载商品目录、筛选、排序、分页和页面组合 |
| 商城 `StorefrontHome`、`ProductDetail`、`ProductReviews` | 首页推荐、商品详情展示、评价加载与展示 |
| 商城 `hooks/useProductView` | 根据授权状态上报商品浏览，并防止同一授权版本重复上报 |
| 新闻 `features/content/Feed`、`ArticleView`、`HotList` | 列表筛选与分页、文章阅读与评论组合、列表和正文复用的推荐栏 |
| `shared/http/createMediaRequest.js` | 新闻与图文站共用的 HTTP / CSRF 处理；各站 `api/request.js` 注入 API 地址并创建独立实例，不共享 CSRF 缓存 |
| 各站后端 `controller` | 路由、输入校验、身份信息和响应组织 |
| 各站后端 `service` | 业务流程和事务边界 |
| 各站后端 `dao` | 数据库查询与写入 |
| 各站后端 `dto` / `model` | 接口数据结构 / 领域与数据库数据结构 |
| `ad-sdk/index.js` | SDK 公共入口，组合各模块并保持现有调用方式 |
| `ad-sdk/personalization.js` | 个性化初始化、授权同步、商品浏览上报 |
| `ad-sdk/delivery.js` | 读取站点位置配置、请求排队、广告去重与占用释放 |
| `ad-sdk/tracking.js` / `event-queue.js` | 广告可见曝光、点击及浏览器暂存补发 |
| `shared/ui/CookieConsent.jsx` / `RegistrationAuthorization.jsx` / `usePersonalization.js` | 注册必选授权、底部 Cookie 提示及授权状态订阅 |
| `shared/ui/useAd.js` | React 广告位多帧请求、占用释放及请求生命周期 |
| `shared/ui/MediaAdCard.jsx` / `media-ad-card.css` | 公共广告渲染、自动轮播、当前帧曝光订阅、无效结果隐藏及样式 |
| `news-media/client/src/features/advertising/ad-card.css` | 新闻列表和详情页特有的广告排版 |
| 媒体站 `features/advertising/AdCard.jsx` | 将本站 API 与 SDK 注入公共广告组件 |
| 平台 `DeliveryController` | 媒体广告请求和站点投放配置接口 |
| 平台 `SlotController` | 预设位置及网站归属查询，所有者广告位管理接口；管理员只读 |
| 平台 `SlotService` / `RecommendationService` | 广告位规则 / 兴趣推荐、随机补齐与候选去重 |
| 平台 `ProductCatalogService` / `ProductCatalogDao` | 商品同步、版本检查、商品查询与关联；同步和关联由外层事务控制 |
| 平台 `AdService` / `AdDao` | 广告创建、审核、投放、预算规则和逻辑删除；商品下架后的广告暂停仍写入广告 DAO |
| `shared/server/.../media/dao/AdReceiptDao` | 媒体投放凭据保存、事件归属校验及过期清理 |
| `shared/server/.../media/dao/AdEventDao`、`service/AdEventService` | 媒体事件持久化、确认接收、退避重试及过期处理 |
| `shared/server/.../media/dao/VisitorDao`、`service/VisitorService` | 媒体本地授权版本、待同步状态、Cookie 同步及撤回恢复 |
| `shared/server/.../media/service/PlatformClient` | 媒体对平台的签名请求、超时和响应状态处理 |
| 两媒体站的同名 DAO / Service | Spring 装配适配层，继承共享实现并注入本站数据库和配置；共享类不注册为独立 Bean |

本轮清理删除了未再使用的 `.ad-card`、`.ad-empty` 样式、本地广告位开关查询及相应建表初始化；将旧 `MediaAdDao` 重命名为 `AdReceiptDao`，移除了广告尺寸的重复解析校验。现有数据库数据未删除，旧库中的 `ad_slot_configs` 不再被应用读取。

图片可能由数据库内容或接口响应引用，Spring 组件、定时任务、DTO 和数据库映射也可能由框架加载，因此不能仅凭缺少普通 import 或方法调用就删除。

报表与历史结算已由 `features/reporting` 的独立页面承担。原通用 `BusinessPage` 已拆为广告位和兴趣档案页面并移除，公共组件移至 `components`，公共筛选 Hook 移至 `hooks`。旧报表、结算、柱状趋势及扣费详情分支及对应请求、样式已清理。商城旧广告提交 DTO、未使用的商城账号判断方法和平台旧提交查询也已移除。

新闻与社媒共享相同的接入算法和 SQL 实现，但仍各自使用独立的数据库、账号和配置，不共享运行时业务数据；商城的接入差异继续保留在商城模块。媒体适配层沿用原有类名及构造注入方式，继承的定时任务由各站 Spring 容器注册。装配回归测试验证任务注册和本站 DAO 注入，平台商品目录回归测试覆盖同步约束及广告创建失败时关联事务的回滚边界。原有接口地址、请求响应字段及返回 410 的迁移提示保持不变，未改动数据库结构、历史数据或图片资源。

验证入口：各站前端 `npm run lint`、`npm run build`；平台前端 `npm run check:routes`、`npm run check:reporting`、`npm run check:media-ads`；各站后端 `mvn clean test`。

SDK 行为回归：在仓库根目录执行 `node --test ad-sdk/tests/*.test.mjs`。身份和队列的 PostgreSQL 隔离测试配置见 [身份与事件可靠性](identity-and-events.md)。

## 文件清理与职责整理（2026-12-28）

- 删除无引用的 `SlotDetails.jsx` 与 `shared/ui/media-ad-connection.css`。广告位信息已由列表展示，旧媒体连接页面已经移除。
- 合并新闻与图文站完全重复的请求实现。商城请求的路径判断、错误提示和授权处理存在差异，继续由商城维护。
- 将新闻正文 `ArticleView` 和复用推荐栏 `HotList` 从 `Feed` 拆出；保持现有路由、数据加载和广告位置。广告回归脚本改为检查独立正文组件，并补齐现行协议必需的 `adSlotId` 测试数据。
- 清理四站旧 `dist`、前端 `.cache`、后端历史 `target` 构建包与测试报告，以及根缓存中的一次性探针、模板、参数文件和可删除日志。清理后重新编译后端，保留当前运行需要的 `target/classes` 及编译元数据；占用中的日志保留，不停止服务。
- `.cache` 中数据库 `.dump` 备份与恢复 `.sql`、本地依赖与 IDE 配置保留。静态图片可能由数据库引用，未按源码搜索结果删除。
- 兴趣归属升级统一由平台启动时的 `InterestOwnershipMigration` 调用 `InterestService.migrateLegacyProfiles()`，移除重复的独立手动迁移入口。
- 正式回归测试仍有维护价值，且不进入 Vite 生产资源或 Maven 主程序类目录，保留。一次性运行探针已从缓存清除。

本轮验证：四站前端 lint / build、平台 routes / reporting / media-ads 检查均通过；`node --test shared/http/tests/*.test.mjs ad-sdk/tests/*.test.mjs ad-platform/client/scripts/auth-destination.test.mjs` 共 16 项通过。四站后端 `mvn -o test -DforkCount=0` 共 194 项，其中 158 项通过、36 项数据库集成测试按环境开关跳过，无失败或错误；未启用真实数据库测试。
