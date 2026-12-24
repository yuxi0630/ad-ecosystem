# 代码职责与清理说明

四个站点各自维护前后端和数据库；跨站点的广告 SDK、媒体广告组件及接入流程放在共享目录。站点的账号、商品、内容等业务仍由本站处理。

| 目录 / 文件 | 职责 |
| --- | --- |
| 各站 `client/src/api` | HTTP 调用、请求与响应转换 |
| 各站 `client/src/hooks` | 加载状态、交互状态及请求生命周期 |
| 各站 `client/src/features` | 按业务划分的页面和组件 |
| 各站后端 `controller` | 路由、输入校验、身份信息和响应组织 |
| 各站后端 `service` | 业务流程和事务边界 |
| 各站后端 `dao` | 数据库查询与写入 |
| 各站后端 `dto` / `model` | 接口数据结构 / 领域与数据库数据结构 |
| `ad-sdk/index.js` | SDK 公共入口，组合各模块并保持现有调用方式 |
| `ad-sdk/personalization.js` | 个性化初始化、授权同步、商品浏览上报 |
| `ad-sdk/delivery.js` | 读取站点位置配置、请求排队、广告去重与占用释放 |
| `ad-sdk/tracking.js` | 广告可见曝光与点击事件上报 |
| `shared/ui/useAd.js` | React 广告请求及曝光订阅生命周期 |
| `shared/ui/MediaAdCard.jsx` / `media-ad-card.css` | 公共广告渲染、无效结果隐藏、通用样式 |
| `news-media/client/src/features/advertising/ad-card.css` | 新闻列表和详情页特有的广告排版 |
| 媒体站 `features/advertising/AdCard.jsx` | 将本站 API 与 SDK 注入公共广告组件 |
| 平台 `DeliveryController` | 媒体广告请求和站点投放配置接口 |
| 平台 `SlotController` | 预设位置查询、广告位创建、修改和删除接口 |
| 平台 `SlotService` / `RecommendationService` | 广告位规则 / 兴趣推荐、随机补齐与候选去重 |
| 媒体站 `AdReceiptDao` | 投放凭据保存、事件归属校验及过期清理 |

本轮清理删除了未再使用的 `.ad-card`、`.ad-empty` 样式、本地广告位开关查询及相应建表初始化；将旧 `MediaAdDao` 重命名为 `AdReceiptDao`，移除了广告尺寸的重复解析校验。现有数据库数据未删除，旧库中的 `ad_slot_configs` 不再被应用读取。

从四个前端入口检查了源码引用链，没有发现可直接删除的孤立前端源码文件。图片可能由数据库内容或接口响应引用，Spring 组件、定时任务、DTO 和数据库映射也可能由框架加载，因此不能仅凭缺少普通 import 或方法调用就删除。

验证入口：各站前端 `npm run lint`、`npm run build`；平台前端 `npm run check:routes`、`npm run check:media-ads`；各站后端 `mvn clean test`。
