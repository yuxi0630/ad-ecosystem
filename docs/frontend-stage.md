# 四站前端阶段说明与测试记录

本阶段按广告平台、电商、新闻、图文顺序完成前端原型，使用已有 React + Vite / React Router，无新增 npm 依赖。所有 server、Java、SQL 和数据库配置均保留。

## 启动与切换

分别在各项目 client 目录执行 npm install（已有依赖可省略）、npm run dev：

| 网站 | 地址 | 风格 / 功能 |
| --- | --- | --- |
| ad-platform | http://localhost:3002 | 蓝色管理后台；三角色工作台、会员审核与凭证、广告审核及投放、广告位、兴趣档案、统计趋势、结算和日志详情 |
| ecommerce | http://localhost:3001 | 栖物生活商店；商品分类搜索、分页详情、消费者及商家账号、商品管理、分类标签、广告提交 |
| news-media | http://localhost:3003 | 澄明资讯；新闻分类搜索、时间排序、分页正文、横幅和侧栏广告 |
| social-media | http://localhost:3004 | 拾光图文；信息流、分类搜索、排序分页、帖子详情、信息流广告、账号、发帖、评论、点赞、收藏及个人中心 |

广告平台提供 admin、advertiser、publisher，电商站提供 consumer、merchant，图文站提供 demo。内置演示账号密码均为 demo123。图文站支持注册仅用于本机的演示账号，新闻站支持匿名浏览。

各 client/.env.example 包含 VITE_USE_MOCK 和 VITE_API_BASE_URL。默认 Mock；复制为 .env.local 并设置 VITE_USE_MOCK=false，重启 Vite 后调用真实 API。广告平台原有 CSRF、Cookie Session 和错误处理路径保留，代理修正为 8082。其他站点代理分别为 8081、8083、8084。Vite 缓存放在 client/.cache，避免 node_modules 缓存目录权限影响本地运行。

Mock 数据按 src/mock 模块划分，api 统一调用，Hooks 集中 src/hooks。演示数据保存在各站独立 localStorage，登录状态保存在 sessionStorage，刷新可恢复。清理对应站点浏览器存储可重置样例。浏览器之间不共享数据，电商模拟提交不会同步广告平台，本阶段不伪造真实跨站调用成功。

## 接口约定

已有广告平台 /auth/*、/admin/members/*、/member/me 沿用现有接口字段和响应结构。其他接口为前端待联调契约，不意味着后端已实现：

| 范围 | 路径 | 方法及数据 |
| --- | --- | --- |
| 平台业务 | /console/ads、slots、interests、reports、settlements、logs、trend | GET 返回记录数组；ads/slots POST 接收完整表单；interests DELETE 接收 id；日志、统计、结算只读 |
| 商店 | /products | GET 商品数组；POST 新增或按 id 更新；DELETE 按 id 删除 |
| 商店 | /categories、/tags | GET 名称数组；POST {name}，去空格并拒绝重复 |
| 商店 | /submissions | GET 提交记录；POST 商品及广告表单，返回演示待审核记录 |
| 商店账号 | /session、/login、/logout、/register、/profile | GET session；其余 POST，返回账号或空对象 |
| 媒体 | /articles、/content-categories、/ad | GET 内容数组、分类数组、广告对象；广告出错显示空位，不阻断正文 |
| 图文账号 | /auth/session、/auth/login、/auth/register、/auth/logout | 会话用 GET，其余用 POST，返回 `{ user }`。退出后 user 为 null |

商品字段：id/name/price/category/tags/description/merchantId/merchant/imageUrl/status。广告字段包含需求要求的商品归属、素材、链接、预算、计费、时间、独立审核和投放状态。媒体内容字段 id/title/category/author/publishedAt/cover/summary/body。尚未实现接口在真实模式显示错误，绝不自动退回 Mock。后端开发时须确认分页响应、字段规范、CSRF 和资源归属契约后再接入；不能把前端权限判断当作安全保障。

## 已执行检查

- 四站 npm run build：通过。
- 四站 npm run lint：通过（排除 Vite 生成缓存；新闻页未使用变量已修复）。
- 广告平台 npm run check:routes：34 个路由、角色和会话渲染检查通过。
- 根目录 node scripts/check-mock-flows.mjs：验证未登录拒绝、普通会员访问日志拒绝、广告归属、审核前禁止投放、预算与商品价格校验、驳回原因必填、修改素材重新审核、商品上下架、仅上架商品提交广告、重复分类拒绝、退出及两个媒体的数据契约。
- 浏览器：管理员登录、广告审核成功提示和下一页；电商分类筛选、商家登录、商品管理、广告表单及模拟提交结果；新闻分类和详情正文；图文分页、授权与撤回均已操作验证。检查后台与图文截图，无明显布局异常。后台窄屏使用顶部折行导航。

## 尚未验证及正式验收边界

未执行真实后端、数据库、Cookie Sync、推荐算法、有效曝光、事件上报、计费事务、结算及审计持久化测试。兴趣重新计算入口仅演示，趋势、结算和日志使用示例数据。商城与图文站包含本地生成的演示配图。尚未逐项验证全部浏览器、设备尺寸与网络故障组合。

正式交付须关闭 Mock，核心数据全部来自真实后端和各自独立数据库，并执行 requirements.md 第20节验收；前端检查不能替代真实业务验收。

## 图文站微博式界面调整

- 以灰色页面背景、橙色强调色、白色卡片重新设计：顶部导航、左侧兴趣频道、中间单列图文动态、右侧访客欢迎及话题入口。
- 独立 PostCard 组件展示作者头像、时间、分类话题、摘要、详情及图片，保留信息流中明确标识的 Mock 广告与商品跳转。
- 新增本地点赞、收藏、收藏列表和分享链接弹窗；状态由 src/hooks/useReactions.js 管理，刷新后保留。无社交后端或真实热度排名。
- 保留搜索作者/图文、分类、发布时间排序、分页、详情及授权偏好。窄屏通过 CSS 将频道切换为横向导航，隐藏右栏。
- 实际浏览器验证：点赞与收藏选中态、收藏列表筛选、分享弹窗及链接、展开全文至详情；已检查桌面截图。构建和 ESLint 通过。移动设备实机尚未测试。

## 新闻站门户风格调整

- 参考人民日报类新闻门户的红白主色、报刊式站名、红色栏目导航、头条要闻、高密度列表和正文排版，保留澄明品牌，不使用官方标识。
- 新增手动焦点图切换、要闻速览及分栏目精选，保留搜索、分类、排序、分页、正文、横幅和侧栏广告。
- 丰富 src/mock/content.js 中的虚构新闻标题，所有数据仍经 src/api 调用；未修改任何后端或数据库功能。
- 浏览器实际验证：下一条焦点新闻与选中态、关键词搜索、正文打开、城市栏目导航、下一页；检查门户截图。构建及 ESLint 通过。图片仍为本地占位插画，未进行移动设备实机测试。

## 电商站小兔鲜式商城调整

- 参考小兔鲜类商城的青绿色主色、深色顶部账号栏、品牌与搜索区、横向导航、深色分类侧栏、推荐横幅、商品精选与分类楼层。保留栖物优选独立品牌及已有角色、业务边界。
- 首页推荐横幅支持切换商品和跳转详情；列表保留分类、关键词搜索、分页，新增价格升降序；详情重新组织图片、价格、分类标签、所属商家与同类商品。
- 抽出 ShopHeader 与 ProductCard；数据仍经 src/api 获取，不在页面硬编码业务记录。新增背包、阅读灯、运动鞋和陶瓷杯本地 SVG 占位插画，Mock 数据按品类使用图片。旧演示记录仅在名称/标识匹配且仍用原始占位图时刷新图片，保留商家编辑及自定义素材。
- 保留消费者/商家账号、商家商品管理、广告提交和授权偏好，不新增购物车、订单、支付或后端业务。
- 浏览器已验证首页截图、横幅切换及商品详情、阅读灯搜索、家居分类、价格升序（89/89/189/189/189）、列表下一页。构建、ESLint、现有 Mock 业务流程检查通过。窄屏布局已配置，未进行移动设备实机测试。

## 四站正式界面精简

- 四站统一移除装饰渐变、阴影、多余彩色面板和重复标语；品牌色仅用于品牌、主操作、选中态及必要状态。清理已删除元素的专用样式。
- 广告平台采用白色侧栏和简洁工作台，登录页去除宣传分栏；移除页面英文装饰标题和大段环境横幅，保留单一 Mock 环境标记及登录演示账号提示。
- 电商移除宣传口号、服务承诺图标、彩色分类楼层侧卡和页脚大面积深底；推荐区直接展示商品名称、价格与跳转，商品插画去除背景装饰及英文水印。
- 新闻移除顶部重复说明、品牌旁标语、整条红色导航底及图文渐变遮罩，保留红色品牌、细分隔线、新闻标题和栏目结构。
- 图文移除欢迎面板、装饰符号、非真实认证徽章、假热榜、侧栏宣传和图片叠加文案；右栏改为可跳转的最新图文，动态以内容及分隔线组织。
- 三个内容站的隐私选择完成后收起为隐私设置入口；可以重新打开、关闭或撤回授权。Mock 标记、广告标识及必要错误/状态提示继续保留。
- 已在浏览器检查四站实际布局截图，验证平台登录和会员页面、电商搜索、图文收藏、新闻分类以及隐私面板收起/重开/关闭；构建、静态检查、34项路由及现有Mock业务检查通过。未执行真实后端联调或移动设备实机验收。

## 基础底色调整（保留必要层级）

按用户澄清，精简只针对多余装饰，不去除基础页面底色：广告平台恢复浅灰画布和白色业务面板；电商恢复浅灰页面、白色商品专区及淡绿色推荐区域；新闻保留浅灰外边缘、白色阅读区和浅灰辅助区；图文恢复浅灰画布、白色动态/侧栏卡片及浅橙选中态。继续不使用装饰性渐变、夸张阴影或宣传欢迎块。

本次主要调整样式，未修改 API、Mock 业务流程或后端。四站构建通过，浏览器检查了商城、新闻、图文和广告平台登录页；同时去除商城品牌旁重复的文字标记。

## 电商视觉重新设计

- 重写 storefront.css，统一偏深的青绿色、浅灰页面、低饱和推荐区和白色商品卡片，整理页头/导航/内容的间距、字级及对齐，保留必要底色，不增加宣传装饰块。
- 首页改为分类侧栏与均衡推荐区、四个分类快捷入口、两行商品网格，去掉重复的分类商品楼层。商品图片统一容器和比例，标题左对齐，价格与辅助信息分层。
- 详情统一图片展示、价格面板、商品属性和操作按钮；列表统一筛选、排序、商品网格、空态与分页。搜索补充支持分类名称。
- 保留账号、商家工作室、商品管理及广告流程。无新增依赖、后端业务或真实交易功能；商品图片仍为本地 Mock 插画。
- 构建、ESLint、现有 Mock 业务检查通过；浏览器验证首页和详情截图、推荐切换及跳转、搜索空态、分类、家居价格升序。窄屏样式已配置，未进行移动设备实机验收。

## 商品列表去重与卡片辨识度

删除列表内与顶部导航重复的分类筛选行，直接使用顶部导航切换分类。移除包围整个列表的白色大面板，让独立白色商品卡片与浅灰画布形成区分；加深卡片边框、分开图片与文字区域、增强商品名称和价格层级。保留排序和分页。构建及 ESLint 通过，浏览器检查列表截图，并验证顶部家居分类和价格排序正常。

## 新闻和图文站背景对比修正

此前基础灰度过浅，新闻站白色内容区占比过大，导致背景与内容分区不明显。本次将背景变量显式应用到 html、body 和 #root，避免只依赖根元素背景；新闻站使用 #e9edf1 页面画布、带边界及间距的白色阅读区、红色栏目导航和浅灰侧栏；图文站使用 #e8edf1 灰蓝画布、独立白色频道导航/动态/侧栏卡片及清晰边框。保留简洁内容，不恢复宣传欢迎面板和装饰渐变。

两站构建通过。本次未启动 Vite 或预览服务，未执行浏览器视觉验收；用户自行运行的开发服务可通过热更新查看。

## 图文站整体重设计（统一微博式信息流）

整体重写 styles.css 与 media.css，移除历次叠加覆盖，统一灰色页面、白色顶栏/卡片、橙色交互色、线性图标、字体与间距。顶部集中搜索；左侧为首页、收藏及兴趣频道；中间为单列动态与排序；右侧为话题入口、实际本站样例图文数与更多发现。帖子统一作者、时间、话题、正文、图片和分享/收藏/点赞工具栏，保留广告标识及商品跳转。

替换重复的新闻式样例文案，加入不同的城市、桌面、阅读插画，仍使用明确标识的 Mock 内容；真实推荐、社交后台及日志均未实现。没有注册/关注/评论等超出需求的社交入口。

构建、ESLint 与现有 Mock 流程检查通过；借用用户现有3004服务检查首页截图、顶部搜索、点赞收藏、收藏页、分享弹窗、详情正文和频道跳转，没有启动新 Vite 服务。移动端样式已配置，未进行移动设备实机验收。参考入口：https://weibo.com/（本次网页读取被重定向至北美站，未声称像素级复刻）。

## 新闻站版式再次整理

针对截图中页头过大、搜索单独占行、重复栏目标签、正文外层大面板和侧栏比例不协调的问题，重写新闻站基础与业务样式：页头整合品牌与全局搜索，压缩导航高度，删除列表重复分类标签，以正文列表和独立侧栏两列呈现内容。保留灰色页面和白色内容区，统一常规中文字体、间距及字号，调整首页、列表和详情排版。

构建、ESLint、Mock流程检查通过。使用用户现有3003服务验证科技栏目截图、全局搜索及详情跳转，未启动新的预览进程。

## 图文站底色层级补充

页面背景加强为灰蓝色，左侧频道采用淡蓝灰底色，选中频道为浅橙底色；动态仍为白色卡片，工具栏增加极浅暖灰，话题区增加浅暖色底，操作栏保持浅灰辅助底色。无新增宣传装饰块或渐变。

构建、ESLint、Mock流程检查通过。使用用户现有3004服务检查首页截图及频道切换选中态，未启动新的预览进程。

## 新闻站辅助配色

保留主导航的新闻红，在不改变紧凑版式的前提下增加：浅暖红栏目标题栏和类别标签、米白精选/延伸阅读侧栏、浅米色正文摘要和暖棕强调线、浅暖色首页头条区及要闻标题。文章列表及正文主体仍为白色，页面画布为浅灰蓝，避免彩色大底干扰阅读。

构建通过；使用现有3003服务检查科技列表及详情截图，核对栏目标题、侧栏、标签与摘要底色；未启动新后台进程。本次只调整样式与需求说明，未修改业务接口。

## 经典微博方向细化

用户明确选择“经典微博：橙色、紧凑动态、清晰三栏”。据此收紧页头和动态间距，三栏调整为160px导航、最大640px内容与280px侧栏；左侧白底导航与浅橙选中态，右侧仅话题标题保留浅暖色。增强作者、正文和操作文字的字号及对比度，话题移至正文标题前，单张配图缩为320px上限与16:10比例，减少大图挤占信息流。保留灰色画布、白色卡片和全部现有交互。

构建、ESLint通过；使用既有3004服务检查首页截图及话题频道跳转，未启动新预览进程。移动端保持原有响应式结构并同步提高可读性，未执行实机验收。

## 栖物优选商城改版

首页将推荐轮播与分类入口并列，列表页保留搜索、分类、排序和分页，详情页突出商品大图、价格及规格。五张 ImageGen 商品图保存在 [商城静态图片目录](../ecommerce/client/public/visuals)，文件名以 `-photo.jpg` 结尾。旧版 Mock 商品只在默认示意图与原商品匹配时切换到新素材。

图片使用以下提示词模板，分别替换其中的 `{subject}`。

> Square studio ecommerce catalog photograph of {subject}. One item only, fully visible, centrally composed with generous 16% negative space all around, sitting on a smooth pale warm gray-beige seamless paper sweep. Natural soft daylight from the top left, diffused short contact shadow, true to life product materials and quiet neutral styling, high-end contemporary Chinese lifestyle shop photography. No hands, no people, no letters, no text, no visible brand logos, no watermark, no props or graphics. Background approximately #eeebe5.

- `headphones-photo.jpg` — a pair of charcoal grey wireless over-ear noise-cancelling headphones, turned slightly to a three-quarter view with the headband arch intact, upright on the ear cups
- `backpack-photo.jpg` — one warm stone-olive lightweight minimalist urban backpack, matte canvas, simple black carry loop, zipped, standing upright three-quarter side view
- `lamp-photo.jpg` — one small sculptural sage-green desk reading lamp, low matte metal dome shade with angled support and broad circular base, at three-quarter view
- `sneaker-photo.jpg` — one warm white mesh and grey suede everyday running sneaker with olive accent, three-quarter side view, toe at left, subtle dark grey outsole
- `cup-photo.jpg` — one ivory glazed ceramic pour-over coffee mug, delicate fine ridges, simple round handle, slight three-quarter view, empty

构建、ESLint、Mock 流程、带商品数据的页面渲染与默认素材迁移检查通过。实际浏览器点击流程待复核。

## 四站前端代码清理

四站统一使用原生 Fetch API，移除了未引用的 Axios。广告平台仅在报表页请求趋势数据。电商 Mock 保留商品、商家和账号接口，新闻 Mock 保留资讯及广告接口，图文 Mock 保留资讯、广告及图文账号接口。

清理后四站构建、Lint、广告平台 34 项路由与角色检查，以及仓库级 Mock 流程检查均通过。真实后端联调与数据库验收仍按需求正文第 19、20 节执行。
