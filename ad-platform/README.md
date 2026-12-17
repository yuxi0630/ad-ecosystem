# ad-platform 账号与会员管理

仅在现有 client / server 内开发，其他网站保持原样。前端 React + Vite，后端 Java 21 / Spring Boot / Spring Security / Spring JDBC，数据库 PostgreSQL advertising_db。

## 启动

1. 创建空数据库 advertising_db（使用有建表权限的专用数据库用户）。
2. 配置后端环境变量，启动 server 中的 Maven Spring Boot 应用。
3. client 中执行 npm install 和 npm run dev，浏览器访问 http://localhost:5173。Vite 已将 /api 代理至 8081；前端必须通过同源代理访问，生产反向代理也需保留 /api。

| 环境变量 | 用途 |
| --- | --- |
| AD_PLATFORM_DB_HOST / AD_PLATFORM_DB_PORT | 默认 localhost / 5432 |
| AD_PLATFORM_DB_NAME | 默认 advertising_db |
| AD_PLATFORM_DB_USERNAME / AD_PLATFORM_DB_PASSWORD | 必填，数据库账号与密码 |
| AD_PLATFORM_DB_INIT | 默认 always，执行幂等 schema.sql；已有表结构变化需另行迁移 |
| AD_PLATFORM_ADMIN_USERNAME / AD_PLATFORM_ADMIN_PASSWORD | 首次初始化管理员时设置，密码至少6字符、至多72字节；成功后移除；不会重置已有账号密码 |
| AD_PLATFORM_CREDENTIAL_KEY | 随机32字节的 Base64 编码 AES 密钥，生成凭证前必须配置，需持久保存并限制访问 |
| AD_PLATFORM_COOKIE_SECURE | 本地 HTTP 默认 false；HTTPS 环境设置 true |

初始化 SQL 位于 server/src/main/resources/schema.sql，默认自动执行；也可通过 psql 手工执行。管理员不提供公开注册。

## 接口约定

所有接口前缀 /api，业务请求及响应使用 JSON；列表返回数组、详情返回对象、无返回值的操作响应为空，错误统一为 {message}。数据库查询返回字段使用 snake_case，申请请求使用 camelCase。登录后先重新获取 CSRF。

| 接口 | 功能 |
| --- | --- |
| GET /auth/csrf | 获取 token 和 headerName |
| POST /auth/register | username、password、role、application（memberName、websiteName、websiteUrl、contactName、contactInfo） |
| POST /auth/login | username、password；返回当前账号 |
| GET /auth/me | 当前账号，不包含密码哈希 |
| POST /auth/logout | 销毁当前 Session |
| PUT /auth/password | currentPassword、newPassword，修改后退出当前会话 |
| GET /member/me | 自己的会员、审核历史及凭证元数据 |
| PUT /member/me | 驳回后修改并重提申请 |
| GET /admin/members?name=&type=&state= | 按名称、类型、审核状态过滤，最近500条 |
| GET /admin/members/{id} | 会员详情与审核历史 |
| POST /admin/members/{id}/reviews | result 为 APPROVED / REJECTED，驳回 reason 必填 |
| PUT /admin/members/{id}/status | status 为 ACTIVE / DISABLED |
| PUT /admin/members/{id}/account-status | 单独管理登录账号状态 |
| POST /admin/members/{id}/credentials | 生成或轮换，apiSecret 仅在此响应显示一次 |
| DELETE /admin/members/{id}/credentials | 停用凭证 |

所有写操作（包括登录、注册、退出）必须携带 GET /auth/csrf 返回的请求头并保留 Session Cookie。未认证返回401，无权限或 CSRF 无效返回403，冲突409，参数错误400。

会员审核和账号状态独立；停用会员仍可登录查看资料，停用账号则下次请求即失效。普通会员仅有 /member/me，无法通过传入账号或会员 ID 操作他人资源。/api/business/** 为未来正式业务预留实时审核与启用状态检查，尚无具体业务接口。管理员接口仅 ADMIN 可访问。

凭证使用独立随机 API Key / Secret，AES-256-GCM 加密保存 Secret，查询仅返回元数据。轮换保留 siteId 并立即替换旧 Key / Secret；停用会员或账号会停用凭证，重新启用不会自动恢复凭证，需管理员重新生成。本阶段未实现跨站 HMAC 验签。

## 验证

client: npm run build、npm run lint。

server: Java 21 下执行 mvnw.cmd test。真实数据库集成测试默认跳过；仅针对独立的一次性测试数据库设置 AD_PLATFORM_INTEGRATION=true、数据库连接变量、AD_PLATFORM_ADMIN_USERNAME=integration_admin、AD_PLATFORM_ADMIN_PASSWORD=IntegrationPass_123 及随机 AD_PLATFORM_CREDENTIAL_KEY，再执行测试。测试创建随机账号与会员记录，不可针对生产库运行。

测试覆盖 CSRF、重复用户名、禁止管理员注册、错误密码、会话、角色与资源隔离、驳回与重提、审核状态并发保护、凭证轮换与查询脱敏、停用会员和账号、注销。没有实现广告投放、采集、推荐、结算及跨站签名。

## 后端代码结构

启动入口为 com.adplatform.AdPlatformApplication。controller 分为 AuthController（认证与账号）、MemberController（当前会员）及 AdminMemberController（管理员会员审核、状态和凭证）。service 包按 AccountService（注册、登录、当前账号与密码）、MemberService、CredentialService 拆分事务和业务规则；dao 包按 AccountDao、MemberDao、CredentialDao 拆分 JDBC 操作。

model 包包含类型化 Account、Member、SiteCredential，DAO 使用 DataClassRowMapper 映射；SiteCredential 仅携带安全的凭证元数据。dto 保存请求校验和响应映射，保持原有 JSON 字段兼容；config 统一保存 Spring Security 配置、实时权限校验及安全管理员初始化；exception 保存统一异常响应和业务前置条件。

## 前端代码结构

顶层按明确职责划分，业务页面及其局部状态按模块聚合。保留现有 React + Vite、Session + Cookie 和后端接口。

```text
client/src/
├── api/                       # 全部后端接口，统一入口
│   ├── request.js             # Cookie、CSRF、错误响应
│   ├── auth.js                # 注册登录、当前账号、改密
│   └── member.js              # 入驻、审核、状态、凭证
├── components/
│   └── Badge.jsx              # 通用状态标签
├── app/
│   ├── App.jsx                # 应用装配
│   ├── routes.jsx             # 页面路由
│   ├── ProtectedRoute.jsx     # 登录及角色访问控制
│   └── ConsoleLayout.jsx      # 共用布局与角色导航
├── features/
│   ├── account/
│   │   ├── AuthPage.jsx        # 登录和注册
│   │   ├── Profile.jsx         # 个人账号
│   │   └── AuthProvider.jsx    # 全局认证状态
│   └── members/
│       ├── MemberList.jsx      # 管理员会员列表
│       ├── MemberPage.jsx      # 绑定路由及访问模式
│       ├── MemberView.jsx      # 资料、审核、状态、凭证
│       ├── ApplicationFields.jsx # 入驻专用表单，注册页复用
│       └── fields.js           # 入驻字段定义
├── hooks/                     # 集中管理 React Hooks
│   ├── useAuth.js             # 读取认证上下文
│   └── useMember.js           # 会员加载及操作状态
├── pages/                     # 跨业务页面
│   ├── Dashboard.jsx
│   ├── Forbidden.jsx
│   └── NotFound.jsx
├── constants.js               # 角色入口、角色及状态名称
├── utils.js                   # 字段转换与时间格式
├── styles.css                 # 统一样式
└── main.jsx
```

所有 HTTP 请求经过 api/request.js，页面及状态逻辑仅调用 api/auth.js 或 api/member.js。components 保存跨业务的通用 UI；专用表单放在对应 features 下，React Hooks 集中放在 hooks 下。app 组合页面、布局和认证状态，api 不依赖页面。三种角色通过路由、导航和视图参数区分，共用业务页面。

入口为 /admin、/advertiser、/publisher；保留 /account、/membership、/admin/members 及会员详情地址，媒体网站资料另提供 /publisher/website。跨角色地址显示403，未知页面显示404。Dashboard 仅展示当前真实账号和功能入口，不填充模拟统计数据。

不预建广告、广告位、兴趣档案、统计和结算的空目录。实际开发时再新增对应接口和业务模块。

前端验证：npm run build、npm run lint、npm run check:routes。路由验证通过服务端渲染真实组件树检查25种页面、角色及登录状态组合，不替代浏览器端交互或后端权限验证。
