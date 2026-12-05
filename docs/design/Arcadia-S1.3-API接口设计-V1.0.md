# Arcadia · S1.3 RESTful API 接口设计

| 文档属性 | 内容 |
| --- | --- |
| 项目 | Arcadia 数字游戏商城 |
| 阶段 | S1.3 RESTful API 接口设计 |
| 版本 | V1.0（审查修订后的正式设计） |
| 上游基线 | S1.1 总体架构设计 V1.3（仅技术选型更新）；S1.2 数据库设计 V1.3 |
| 范围 | V1.0 + 愿望单 + 折扣活动 |
| 状态 | 已确认 21 项审查修订；待实现、联调与测试 |

> 本文定义前后端接口契约，不包含 Controller、Service、Mapper、SQL 或前端业务实现。JSON 与 Mermaid 仅用于描述接口数据和流程。所有示例 ID、游戏价格及统计数字均为演示数据。本文不修改上游架构与数据库文档。

## 一、设计目标与边界

Arcadia 采用 Vue 3 + TypeScript 前端、Spring Boot 模块化单体后端、MySQL 8、Redis 和 OSS。六个业务模块内部使用 Controller / Service / Mapper 三层架构。以单 JWT 认证，不签发 Refresh Token，不建立服务端登录 Session，不实现自动续期。数字游戏采用模拟支付及系统内游戏库授权，不涉及真实支付、物流、实体库存、退款或真实商业游戏许可证。

API 面向业务能力而非数据表 CRUD。一个支付请求负责完成多表本地事务，前端不直接操作支付流水、权益、日志或邮件任务。公共商品信息和个人游戏状态分离，统计基于实际模拟交易数据。

```mermaid
flowchart TD
    Store[玩家端 Vue] --> Axios[Axios 请求层]
    Admin[管理端 Vue] --> Axios
    Axios --> Nginx[Nginx HTTPS /api/v1]
    Nginx --> Security[Spring Security 单 JWT]
    Security --> MVC[Spring MVC 参数与路由]
    MVC --> User[User]
    MVC --> Catalog[Catalog]
    MVC --> Trade[Trade]
    MVC --> Library[Library]
    MVC --> Operation[Operation]
    MVC --> Notification[Notification]
    User --> DB[(MySQL)]
    Catalog --> DB
    Trade --> DB
    Library --> DB
    Operation --> DB
    Notification --> DB
    Security --> Redis[(Redis)]
    Catalog --> OSS[OSS]
    User --> OSS
    Notification --> SMTP[SMTP]
```

### 1.1 模块依赖

- Trade 负责交易协调，调用 Catalog 商品校验、Library 权益及愿望单、Operation 购买日志、Notification 邮件任务登记能力。
- `/me/game-states` 归 Trade 只读聚合服务，调用 Library 的查询能力，Library 不反向依赖 Trade。
- Catalog 首页热门游戏使用专门的只读聚合查询读取已完成订单及明细，不调用 Trade 交易协调服务；Operation 统计查询同样只读访问业务表。
- 浏览日志通过 Operation 的单向记录能力写入；Operation 不反向调用 Catalog 业务服务。Notification 从任务 payload 生成邮件，不反向执行交易。
- 跨模块写入通过所属模块 Service 完成，并加入同一个 MySQL 交易事务。公共基础设施不反向依赖具体业务。

```mermaid
flowchart LR
    Trade --> Catalog
    Trade --> Library
    Trade --> Activity[Operation 行为记录]
    Trade --> Notification
    Library --> Catalog
    Catalog --> Activity
    Home[Catalog 首页只读查询] --> DB[(MySQL 订单及目录)]
    Reports[Operation 统计只读查询] --> DB
```

## 二、统一接口规范

### 2.1 路径、方法与权限

生产同源访问，统一前缀 `/api/v1`。下文接口路径均省略此固定前缀。Nginx 转发 API 请求，浏览器使用 HTTPS。开发环境采用 Vite Proxy。所有 JSON 写入使用 `Content-Type: application/json`；文件上传使用 `multipart/form-data`；无请求体接口不接受业务字段。查询参数在 URL 中传递，不传递密码、JWT 或其他敏感凭证。

| 方法 | 约定 |
| --- | --- |
| GET | 读取业务资源，不改变订单、权益等业务状态；详情访问可记录浏览日志 |
| POST | 创建资源或触发业务动作 |
| PUT | 设置完整关系或替换资源 |
| PATCH | 更新指定属性 |
| DELETE | 移除关系或按规则归档资源 |

| 权限 | 含义 |
| --- | --- |
| PUBLIC | 无须登录；商城公开查询支持可选认证 |
| AUTH | 正常登录的 PLAYER 或 ADMIN |
| PLAYER | 正常登录的玩家，仅访问自身资源 |
| ADMIN | 正常登录的管理员，限指定管理能力 |

`/me` 的用户身份来自已验证 JWT，不接受客户端指定任意 userId。`/admin` 的角色以当前账户数据为准，不能仅依赖前端菜单、JWT 声明或 URL 前缀。资源路径中的 ID 必须核实归属；跨账户订单、未拥有游戏库详情、媒体 ID 不属于路径游戏等返回 404，避免暴露目标资源。身份有效但角色不足返回 403。

### 2.2 统一响应、状态码与请求追踪

应用层 JSON 响应统一包含 `code: String`、`message: String`、`data: T|null`、`requestId: String`。后文响应模型均指 data 内部结构；`null` 表示无响应业务数据。列表为空返回 `[]`。成功删除返回 200 + null，不返回 204。201 用于首次创建独立资源；幂等重放与替换返回 200。

```json
{
  "code": "SUCCESS",
  "message": "操作成功",
  "data": {},
  "requestId": "req-a8f219"
}
```

错误响应使用对应非 2xx HTTP 状态及稳定错误码；message 可本地化，不作为程序判断依据。除本文明确规定错误详情模型的场景外，data 为 null。参数校验失败可返回 `ValidationErrors`；不得返回异常堆栈、数据库 SQL、密钥或密码。Nginx 生成的 413、502 等不一定符合 JSON 包装，Axios 应兼容非标准响应。

| HTTP | 用途 |
| --- | --- |
| 200 | 查询、更新、删除、支付、幂等重放成功 |
| 201 | 注册、首次创建订单、商品、分类项、促销、媒体 |
| 400 | 参数或请求体不合法 |
| 401 | 未认证、凭证无效、认证版本失效 |
| 403 | 已认证但缺少角色权限 |
| 404 | 资源不存在或不属于当前用户 |
| 409 | 唯一约束、价格、资源状态或并发业务冲突 |
| 413 | 请求文件超限 |
| 415 | 不支持的请求或图片格式 |
| 422 | 明确的模拟支付失败 |
| 429 | 请求频率超限，可附 Retry-After |
| 500 | 未预期的服务端异常；写入结果可能需重新查询 |
| 503 | 必要依赖暂不可用；不等同于凭证失效 |

`requestId` 由服务端生成，标识单次 HTTP 请求，并贯穿服务端日志；`Idempotency-Key` 由客户端生成，标识一次创建订单业务，对应 orders.request_id。两者不可混用。网络重试时追踪 ID 可以变化，幂等键不能变化。

### 2.3 数据类型及序列化

| 类型别名 | API 表示及校验 |
| --- | --- |
| ID | JSON 字符串，规范化十进制正整数，无前导零，范围 1 至 9223372036854775807；路径及查询参数同样校验 |
| Money | 非负十进制字符串，固定两位小数，例如 `"198.00"`，最大 `"9999999999.99"`（DECIMAL(12,2)）；不接受科学计数法、NaN 或浮点 JSON 数字 |
| TotalMoney | 报表跨订单聚合金额，非负十进制字符串、两位小数，不受单订单字段上限限制 |
| Date | YYYY-MM-DD，有效日历日期 |
| Time | ISO 8601 UTC，例如 `2026-12-04T12:00:00Z`；请求时间统一 UTC，数据库按 UTC 保存，展示由前端转换 |
| Int | JSON 整数，按字段范围校验 |
| Count | 非负整数；普通列表和当前规模统计使用 JSON 安全整数，超出安全范围须升级契约而非静默舍入 |
| Bool | JSON true / false；查询参数仅接受 true / false |
| String | 文本，按字段限制长度；不信任来自用户的 HTML |
| Enum | 大写可读字符串，后端映射数据库枚举 |
| URL | 服务端生成的资源访问地址，可为短期签名地址 |
| T[] | 数组；空集合为 [] |
| T? | 可为 null；其余响应字段均非空，除非明确说明 |
| Page<T> | 分页对象，见下文 |

业务币种固定 CNY，金额由服务端精确十进制计算；前端不使用浮点运算作为成交依据。折扣百分比采用 0～100 的整数，按实际优惠比例向下取整供展示；原价为零时为 0，不执行除零。数据库 BIGINT 不以 JSON 数字传输。

### 2.4 请求校验、PATCH 与分页

- 所有写入 DTO 使用字段白名单，拒绝未知字段；拒绝非法枚举、重复 JSON 属性、错误类型和越界数据。不能直接绑定 Entity。所有必要约束服务端再次校验。
- PATCH 未提供的字段保持不变；显式 null 只允许用于可空字段，表示清除；非空字段传 null 或空更新对象返回 400。PUT 完整替换目标关系；GET 和无请求体操作不接收业务 body。
- 参数说明中的 `必填` 表示必须提供；`可选` 表示省略使用规定默认值或不筛选；PATCH 的字段均可选但至少一项有效。空数组仅在允许清空关系时有效。
- 分页参数 `page` 默认 1（1～10000），`pageSize` 默认 20（1～100）；超界返回 400。空页返回 items=[]、total 等仍真实；totalPages 在 total=0 时为 0。排序字段为每个接口白名单；所有排序追加 ID（或唯一订单号）作为稳定次级排序键。无分页接口不得擅自接受分页参数。
- `keyword` 默认无筛选，去除首尾空白，最大 100 字符。多 ID 查询采用重复参数，例如 `categoryIds=1&categoryIds=2`；不使用逗号拼接。分类与标签每类最多 20 个，游戏状态查询最多 100 个；无重复 ID。SQL 使用参数绑定，排序字段由服务端白名单映射。
- 时间筛选采用左闭右开 [startAt,endAt)；同时提供时必须 startAt < endAt。报表的日期范围规则见 Operation；一般列表可单侧筛选。

分页 data 模型：`items: T[]`、`total: Count`、`page: Int`、`pageSize: Int`、`totalPages: Count`。

### 2.5 认证与缓存

请求头 `Authorization: Bearer <token>`；固定 JWT 有效期暂定 3600 秒，客户端存放 sessionStorage。JWT 包含 sub、jti、iat、exp、认证版本、签发方和受众等必要声明，不保存密码。校验签名及允许算法、签发方、受众、时间声明、Redis 撤销名单、MySQL 当前账户状态及认证版本。注销成功须以 Redis 撤销记录写入成功为前提；TTL 覆盖剩余有效期及允许时钟偏差。修改密码、禁用账户或角色变更在同一事务中递增 auth_version。

商城公开查询可选认证：无 JWT 按游客；有效 JWT 关联身份（响应公共商品字段保持一致）；明确无效 JWT 返回 401；认证依赖故障时公开查询降级匿名，不从未经验证的声明读取用户 ID。注册、登录不依赖已有 JWT，前端不附带旧凭证。受保护接口 Redis 不可用返回 503，禁止跳过撤销检查；撤销名单完整性不明时暂停认证并轮换密钥。登录限流不可用不无条件放行。

Axios 对受保护或可选认证请求的凭证类 401 清除**该次请求使用且仍为当前凭证的 JWT**，避免旧请求迟到的响应清除新登录状态；403、404、503 和网络故障不清除有效凭证。登录失败的 401 由登录页处理。密码修改成功后主动清除凭证并重新登录。注销网络异常时不得把本地清除凭证误报为服务端撤销成功。

应用响应采用 `Cache-Control: no-store` 作为 V1.0 默认（含公开详情以确保浏览日志经服务端记录），不使用 HTTP 共享代理缓存用户数据或登录响应。Redis 公共游戏缓存仅含公共字段，不含 owned/inCart/wishlisted，不缓存完整 JWT；公共商品缓存可短期最终一致，成交、授权及权限使用 MySQL 权威数据。OSS 静态资源的缓存策略单独配置，签名 URL 不能跨过有效期使用。前端避免 XSS、原始不可信 HTML，生产配置 CSP；JWT 不写入 URL、日志或 Cookie。生产同源，不开放任意来源跨域请求。

### 2.6 通用异常契约

每个接口继承 400 INVALID_PARAMETER、500 INTERNAL_ERROR；受保护接口继承 401 UNAUTHENTICATED / TOKEN_INVALID / TOKEN_EXPIRED / TOKEN_REVOKED / TOKEN_INVALIDATED / ACCOUNT_DISABLED、403 ACCESS_DENIED、503 AUTH_SERVICE_UNAVAILABLE；可选认证商城接口继承凭证无效的 401。请求频率超限可返回 429 TOO_MANY_REQUESTS，必要依赖故障可返回 503 SERVICE_UNAVAILABLE；不支持 Content-Type 返回 415。各接口下方列出的异常为额外业务错误，不重复列通用错误。错误码详见第十一章。

## 三、接口总览

共 58 个 HTTP 方法与路径组合。所有接口沿用第二章公共契约；业务接口的响应 data 类型在第四至第七章定义。

| 模块 | 原方案 | 修订后 | 主要变化 |
| --- | ---: | ---: | --- |
| User | 11 | 11 | 补齐认证与账户契约 |
| Catalog | 26 | 22 | 合并推荐、媒体查询、促销详情及启停 |
| Trade | 12 | 13 | 接管批量个人游戏状态 |
| Library | 6 | 5 | 移出批量状态 |
| Operation | 6 | 4 | 销售报表聚合 |
| Notification | 3 | 3 | 完善通知重试 |
| 合计 | 64 | 58 | 减少 6 个 |

| 编号 | 模块 | 方法 | 路径 | 权限 | 功能 |
| --- | --- | --- | --- | --- | --- |
| 01 | User | POST | `/auth/register` | PUBLIC | 注册玩家 |
| 02 | User | POST | `/auth/login` | PUBLIC | 账户登录 |
| 03 | User | POST | `/auth/logout` | AUTH | 注销当前令牌 |
| 04 | User | GET | `/me/profile` | AUTH | 查询个人资料 |
| 05 | User | PATCH | `/me/profile` | AUTH | 修改个人资料 |
| 06 | User | PUT | `/me/password` | AUTH | 修改密码 |
| 07 | User | PUT | `/me/avatar` | AUTH | 上传或替换头像 |
| 08 | User | DELETE | `/me/avatar` | AUTH | 删除头像 |
| 09 | User | GET | `/admin/users` | ADMIN | 客户列表 |
| 10 | User | GET | `/admin/users/{userId}` | ADMIN | 客户详情 |
| 11 | User | PATCH | `/admin/users/{userId}/status` | ADMIN | 启用或禁用客户 |
| 12 | Catalog | GET | `/store/home` | PUBLIC | 商城首页 |
| 13 | Catalog | GET | `/games` | PUBLIC | 游戏列表与搜索 |
| 14 | Catalog | GET | `/games/{gameId}` | PUBLIC | 公开游戏详情 |
| 15 | Catalog | GET | `/taxonomy` | PUBLIC | 分类与标签查询 |
| 16 | Catalog | GET | `/admin/games` | ADMIN | 管理商品列表 |
| 17 | Catalog | POST | `/admin/games` | ADMIN | 创建游戏草稿 |
| 18 | Catalog | GET | `/admin/games/{gameId}` | ADMIN | 管理商品详情 |
| 19 | Catalog | PATCH | `/admin/games/{gameId}` | ADMIN | 修改商品属性及推荐 |
| 20 | Catalog | PATCH | `/admin/games/{gameId}/status` | ADMIN | 上架或下架商品 |
| 21 | Catalog | PUT | `/admin/games/{gameId}/terms` | ADMIN | 完整替换分类及标签 |
| 22 | Catalog | DELETE | `/admin/games/{gameId}` | ADMIN | 归档游戏 |
| 23 | Catalog | GET | `/admin/taxonomy` | ADMIN | 分类项管理列表 |
| 24 | Catalog | POST | `/admin/taxonomy` | ADMIN | 新增分类项 |
| 25 | Catalog | PATCH | `/admin/taxonomy/{termId}` | ADMIN | 修改分类项 |
| 26 | Catalog | DELETE | `/admin/taxonomy/{termId}` | ADMIN | 删除无引用分类项 |
| 27 | Catalog | GET | `/admin/promotions` | ADMIN | 促销列表 |
| 28 | Catalog | POST | `/admin/promotions` | ADMIN | 创建游戏促销 |
| 29 | Catalog | PATCH | `/admin/promotions/{promotionId}` | ADMIN | 编辑、启用或停用促销 |
| 30 | Catalog | POST | `/admin/games/{gameId}/media` | ADMIN | 新增游戏媒体 |
| 31 | Catalog | PUT | `/admin/games/{gameId}/media/{mediaId}` | ADMIN | 替换媒体文件 |
| 32 | Catalog | PUT | `/admin/games/{gameId}/media/order` | ADMIN | 完整调整截图顺序 |
| 33 | Catalog | DELETE | `/admin/games/{gameId}/media/{mediaId}` | ADMIN | 删除媒体 |
| 34 | Trade | GET | `/me/cart` | PLAYER | 查看购物车 |
| 35 | Trade | PUT | `/me/cart/items/{gameId}` | PLAYER | 加入购物车 |
| 36 | Trade | DELETE | `/me/cart/items/{gameId}` | PLAYER | 移除购物车条目 |
| 37 | Trade | DELETE | `/me/cart/items` | PLAYER | 清空购物车 |
| 38 | Trade | POST | `/me/checkout/quote` | PLAYER | 取得结算报价 |
| 39 | Trade | POST | `/me/orders` | PLAYER | 创建订单 |
| 40 | Trade | GET | `/me/orders` | PLAYER | 个人订单列表 |
| 41 | Trade | GET | `/me/orders/{orderNo}` | PLAYER | 个人订单详情 |
| 42 | Trade | POST | `/me/orders/{orderNo}/pay` | PLAYER | 模拟支付与自动授权 |
| 43 | Trade | POST | `/me/orders/{orderNo}/cancel` | PLAYER | 取消订单 |
| 44 | Trade | GET | `/admin/orders` | ADMIN | 后台订单列表 |
| 45 | Trade | GET | `/admin/orders/{orderNo}` | ADMIN | 后台订单详情 |
| 46 | Trade | GET | `/me/game-states` | PLAYER | 批量个人游戏状态 |
| 47 | Library | GET | `/me/library` | PLAYER | 个人游戏库 |
| 48 | Library | GET | `/me/library/{gameId}` | PLAYER | 已购游戏详情 |
| 49 | Library | GET | `/me/wishlist` | PLAYER | 个人愿望单 |
| 50 | Library | PUT | `/me/wishlist/items/{gameId}` | PLAYER | 收藏游戏 |
| 51 | Library | DELETE | `/me/wishlist/items/{gameId}` | PLAYER | 取消收藏 |
| 52 | Operation | GET | `/admin/statistics/overview` | ADMIN | 运营总览 |
| 53 | Operation | GET | `/admin/statistics/sales-report` | ADMIN | 销售综合报表 |
| 54 | Operation | GET | `/admin/statistics/browse-ranking` | ADMIN | 游戏浏览热度 |
| 55 | Operation | GET | `/admin/activity-logs` | ADMIN | 行为日志列表 |
| 56 | Notification | GET | `/admin/email-tasks` | ADMIN | 邮件任务列表 |
| 57 | Notification | GET | `/admin/email-tasks/{taskId}` | ADMIN | 邮件任务详情 |
| 58 | Notification | POST | `/admin/email-tasks/{taskId}/retry` | ADMIN | 人工安排失败邮件重发 |

## 四、公共 DTO / VO 数据字典

以下为接口逻辑数据模型，不是 Java 类实现。请求体与响应体字段使用 camelCase；未带 `?` 的响应字段必须存在且非空，`?` 表示值可为 null。请求可选性以接口说明为准。模型复用是字段契约复用，并非要求 Java 采用继承。所有模型不包含密码哈希、JWT 签名密钥、OSS 密钥、Redis 内部 Key 或邮件占用标识。

### 4.1 枚举

| 名称 | 取值 |
| --- | --- |
| GameStatus | DRAFT / ON_SALE / OFF_SALE / ARCHIVED |
| OrderStatus | PENDING / COMPLETED / CANCELLED |
| EmailStatus | PENDING / SENDING / SENT / FAILED |
| 用户角色 | PLAYER / ADMIN |
| 账户状态 | ACTIVE / DISABLED |
| 支付类型 | MOCK_PAYMENT / FREE_CLAIM |
| 分类项类型 | CATEGORY / TAG |
| 媒体类型 | COVER / HERO / SCREENSHOT |
| 行为类型 | VIEW / PURCHASE |
| 邮件类型 | PURCHASE_CONFIRMATION |

数据库枚举数值以 S1.2 为准，前端只接收字符串。

### 4.2 ValidationErrors

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| fields | FieldError[] | 错误字段及原因 |

### 4.3 FieldError

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| field | String | 字段路径 |
| reason | String | 脱敏提示，不回显密码或令牌 |

### 4.4 UserBrief

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 账户 ID |
| username | String | 用户名 |
| nickname | String | 昵称 |
| role | PLAYER / ADMIN | 角色 |
| avatarUrl | URL? | 头像地址 |

### 4.5 UserProfile

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| UserBrief 全部字段 | — | 复用 |
| email | String | 当前账户邮箱 |
| createdAt | Time | 注册时间 |
| lastLoginAt | Time? | 最近登录 |

### 4.6 LoginResult

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| accessToken | String | 签名 JWT |
| tokenType | String | 固定 Bearer |
| expiresIn | Int | 秒，初始 3600 |
| user | UserBrief | 登录账户 |

### 4.7 AvatarResult

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| avatarUrl | URL | 新头像访问地址 |

### 4.8 AdminUser

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| UserProfile 全部字段 | — | 复用 |
| status | ACTIVE / DISABLED | 账户状态 |
| updatedAt | Time | 最近更新时间 |

### 4.9 Term

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 分类项 ID |
| name | String | 名称 |
| type | CATEGORY / TAG | 类型 |
| sortOrder | Int | 展示顺序 |

### 4.10 AdminTerm

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| Term 全部字段 | — | 复用 |
| gameCount | Count | 当前关联游戏数，含归档 |
| createdAt | Time | 创建时间 |

### 4.11 Media

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 媒体 ID |
| mediaType | COVER / HERO / SCREENSHOT | 类型 |
| url | URL | 访问地址 |
| sortOrder | Int | 位置 |
| createdAt | Time | 登记时间 |

### 4.12 PromotionView

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 促销 ID |
| name | String | 名称 |
| salePrice | Money | 促销价 |
| startAt | Time | 开始 |
| endAt | Time | 结束（不包含） |

### 4.13 AdminPromotion

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| PromotionView 全部字段 | — | 复用 |
| gameId | ID | 所属游戏 |
| gameName | String | 当前游戏名称 |
| gameStatus | GameStatus | 商品状态 |
| enabled | Bool | 启用开关 |
| phase | UPCOMING / ACTIVE / ENDED / DISABLED | 按时间与开关计算 |
| createdAt | Time | 创建时间 |
| updatedAt | Time | 更新时间 |

### 4.14 GameCard

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 游戏 ID |
| name | String | 名称 |
| coverUrl | URL? | 封面 |
| originalPrice | Money | 原价 |
| currentPrice | Money | 当前有效售价 |
| discountPercent | Int | 展示折扣百分比 |
| categories | Term[] | CATEGORY |
| tags | Term[] | TAG |
| releaseDate | Date? | 发行日期 |

### 4.15 GameDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| GameCard 全部字段 | — | 复用 |
| shortDescription | String? | 简介 |
| description | String? | 详情，纯文本 |
| developer | String? | 开发商 |
| publisher | String? | 发行商 |
| heroUrl | URL? | 宣传图 |
| screenshots | Media[] | 截图按排序 |
| platforms | String? | 展示文本 |
| languages | String? | 展示文本 |
| minimumRequirements | String? | 最低配置文本 |
| recommendedRequirements | String? | 推荐配置文本 |
| promotion | PromotionView? | 当前有效促销 |

### 4.16 GameWrite

创建仅 name、originalPrice 必填，可空字段默认 null；PATCH 所有字段可省略，显式 null 按统一规则。上架必要信息另校验。

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| name | String | 1～200，trim 后非空 |
| originalPrice | Money | 原价 |
| shortDescription | String? | ≤500 |
| description | String? | ≤20000 字符，且 UTF-8 ≤60000 字节 |
| developer | String? | ≤150 |
| publisher | String? | ≤150 |
| releaseDate | Date? | 发行日期 |
| platforms | String? | ≤200 |
| languages | String? | ≤500 |
| minimumRequirements | String? | ≤10000 字符且 UTF-8 ≤60000 字节 |
| recommendedRequirements | String? | ≤10000 字符且 UTF-8 ≤60000 字节 |
| featuredSort | Int? | null 或 1～2147483647 |

### 4.17 AdminGameCard

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 游戏 ID |
| name | String | 游戏名称 |
| coverUrl | URL? | 封面 |
| originalPrice | Money | 原价 |
| currentPrice | Money? | 在售时的有效价格，否则 null |
| status | GameStatus | 生命周期 |
| featuredSort | Int? | 推荐排序 |
| categories | Term[] | 分类 |
| tags | Term[] | 标签 |
| releaseDate | Date? | 发行日期 |
| createdAt | Time | 创建 |
| updatedAt | Time | 更新 |

### 4.18 AdminGameDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| AdminGameCard 全部字段 | — | 复用 |
| shortDescription | String? | 简介 |
| description | String? | 详情 |
| developer | String? | 开发商 |
| publisher | String? | 发行商 |
| platforms | String? | 展示文本 |
| languages | String? | 展示文本 |
| minimumRequirements | String? | 最低配置 |
| recommendedRequirements | String? | 推荐配置 |
| media | Media[] | 全部媒体，按类型、排序、ID |
| promotion | PromotionView? | 在售时的当前有效促销 |

### 4.19 HomeResult

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| featured | GameCard[] | 推荐 |
| popular | GameCard[] | 热门 |
| discounted | GameCard[] | 促销 |
| newReleases | GameCard[] | 新品 |

### 4.20 RelatedGame

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 游戏 ID |
| name | String | 游戏名称 |
| coverUrl | URL? | 封面 |
| status | GameStatus | 商品状态 |
| originalPrice | Money | 原价 |
| currentPrice | Money? | 在售有效价格，否则 null |
| discountPercent | Int | 无优惠或非在售为 0 |

### 4.21 CartItem

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| game | RelatedGame | 关联游戏 |
| createdAt | Time | 加入时间 |
| purchasable | Bool | 仍在售且未拥有 |
| unavailableReason | GAME_UNAVAILABLE / GAME_ALREADY_OWNED? | 不可购买原因，可购买时 null |

### 4.22 CartResult

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| items | CartItem[] | 全部条目 |
| purchasableCount | Count | 可购买数量 |
| totalAmount | TotalMoney | 仅可购买条目有效价格之和；正式订单仍受 Money 上限约束 |

### 4.23 ConfirmedItem

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 请求游戏 ID |
| confirmedPrice | Money | 玩家确认的单款成交价 |

### 4.24 QuoteItem

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 游戏 ID |
| gameName | String | 当前名称 |
| originalPrice | Money | 原价 |
| finalPrice | Money | 服务端有效售价 |

### 4.25 Quote

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| items | QuoteItem[] | 所有请求游戏的报价，按游戏 ID 升序 |
| originalAmount | TotalMoney | 原价合计（动态计算） |
| discountAmount | TotalMoney | 优惠合计（动态计算） |
| totalAmount | Money | 最终应付金额 |

### 4.26 PurchaseConflicts

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| items | PurchaseConflict[] | 全部已识别冲突项 |

### 4.27 PurchaseConflict

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 请求的游戏 ID |
| reason | GAME_UNAVAILABLE / GAME_ALREADY_OWNED | 原因；不存在也归入不可购买，不暴露隐藏商品信息 |

### 4.28 OrderSummary

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| orderNo | String | 对外订单号 |
| status | OrderStatus | 持久化状态 |
| totalAmount | Money | 锁定金额 |
| itemCount | Count | 明细数量 |
| createdAt | Time | 下单时间 |
| expiresAt | Time | 支付期限 |
| completedAt | Time? | 完成时间 |
| cancelledAt | Time? | 取消时间 |
| payable | Bool | 当前状态、期限、在售和未拥有均满足时为 true，仅供展示 |

### 4.29 OrderLine

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 游戏 ID |
| gameName | String | 名称快照 |
| originalPrice | Money | 原价快照 |
| finalPrice | Money | 成交价快照 |
| discountAmount | Money | 动态差值 |

### 4.30 PaymentView

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| paymentNo | String | 支付流水号 |
| paymentMethod | MOCK_PAYMENT / FREE_CLAIM | 支付方式 |
| amount | Money | 支付金额 |
| paidAt | Time | 成功支付时间 |

### 4.31 OrderDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| OrderSummary 全部字段 | — | 复用 |
| items | OrderLine[] | 历史明细 |
| originalAmount | TotalMoney | 明细原价合计 |
| discountAmount | TotalMoney | 优惠合计 |
| payment | PaymentView? | 成功流水或 null |

### 4.32 CustomerBrief

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 玩家 ID |
| username | String | 用户名 |
| nickname | String | 昵称 |

### 4.33 AdminOrderSummary

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| OrderSummary 全部字段 | — | 复用 |
| customer | CustomerBrief | 购买者 |

### 4.34 AdminOrderDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| OrderDetail 全部字段 | — | 复用 |
| customer | CustomerBrief | 购买者 |
| emailTask | EmailTaskBrief? | 确认邮件任务摘要 |

### 4.35 PaymentResult

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| orderNo | String | 原订单号 |
| paymentNo | String | 成功流水 |
| paymentMethod | MOCK_PAYMENT / FREE_CLAIM | 支付方式 |
| amount | Money | 支付金额 |
| status | COMPLETED | 固定完成状态 |
| completedAt | Time | 完成时间 |
| grantedGameIds | ID[] | 该订单已发放的游戏权益 |

### 4.36 GameState

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 请求 ID |
| owned | Bool | 已拥有 |
| inCart | Bool | 购物车关系 |
| wishlisted | Bool | 愿望单关系 |

### 4.37 LibraryItem

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| game | RelatedGame | 当前展示信息 |
| acquiredAt | Time | 获得时间 |

### 4.38 LibraryDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| game | RelatedGame | 当前展示信息 |
| acquiredAt | Time | 获得时间 |
| shortDescription | String? | 简介 |
| description | String? | 详情 |
| developer | String? | 开发商 |
| publisher | String? | 发行商 |
| releaseDate | Date? | 发行日期 |
| heroUrl | URL? | 宣传图 |
| screenshots | Media[] | 截图 |
| categories | Term[] | 当前分类 |
| tags | Term[] | 当前标签 |
| platforms | String? | 支持平台 |
| languages | String? | 支持语言 |
| minimumRequirements | String? | 最低配置 |
| recommendedRequirements | String? | 推荐配置 |

### 4.39 WishlistItem

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| CartItem 全部字段 | — | 相同展示结构，createdAt 为收藏时间 |

### 4.40 ReportRange

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| startDate | Date | 包含起始自然日 |
| endDate | Date | 不包含结束自然日 |
| timezone | String | 报表时区 |

### 4.41 Overview

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| range | ReportRange | 统计范围 |
| registeredPlayers | Count | 当前 PLAYER 总数 |
| onSaleGames | Count | 当前在售商品数 |
| simulatedRevenue | TotalMoney | 范围内模拟成交额 |
| completedOrders | Count | 完成订单数 |
| gamesSold | Count | 授权销量 |

### 4.42 SalesDay

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| date | Date | 报表时区自然日 |
| simulatedRevenue | TotalMoney | 当日模拟成交额 |
| completedOrders | Count | 当日完成订单数 |
| gamesSold | Count | 当日授权销量 |

### 4.43 GameSales

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 游戏 ID |
| gameName | String | 当前游戏名称 |
| gamesSold | Count | 授权销量 |
| simulatedRevenue | TotalMoney | 对应明细成交价合计 |

### 4.44 CategorySales

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| categoryId | ID | CATEGORY 类型 ID |
| categoryName | String | 当前分类名 |
| gamesSold | Count | 归类明细数 |
| simulatedRevenue | TotalMoney | 归类明细成交价合计 |

### 4.45 SalesReport

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| range | ReportRange | 统计范围 |
| trend | SalesDay[] | 按自然日升序，缺失补零 |
| gameRanking | GameSales[] | 销量排行 |
| categorySales | CategorySales[] | 按分类 ID 升序，当前分类，可重复归类 |

### 4.46 BrowseRank

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| gameId | ID | 游戏 ID |
| gameName | String | 当前名称 |
| viewCount | Count | VIEW 日志数量 |

### 4.47 BrowseReport

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| range | ReportRange | 统计范围 |
| ranking | BrowseRank[] | 浏览次数排行 |

### 4.48 ActivityLog

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 日志 ID |
| userId | ID? | 游客为空 |
| username | String? | 游客为空 |
| gameId | ID | 游戏 ID |
| gameName | String | 当前游戏名 |
| actionType | VIEW / PURCHASE | 行为 |
| orderNo | String? | 购买来源订单号，浏览为空 |
| createdAt | Time | 行为发生时间 |

### 4.49 EmailTaskBrief

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| id | ID | 任务 ID |
| status | EmailStatus | 发送状态 |
| sentAt | Time? | SMTP 接受时间 |

### 4.50 EmailTask

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| EmailTaskBrief 全部字段 | — | 复用 |
| orderNo | String | 订单号 |
| emailType | PURCHASE_CONFIRMATION | 邮件类型 |
| recipient | String | 收件邮箱快照，管理权限下可见 |
| retryCount | Int | 已领取重试次数 |
| nextRetryAt | Time? | 下次领取时间 |
| lastError | String? | 脱敏原因 |
| createdAt | Time | 创建 |
| updatedAt | Time | 更新 |

### 4.51 EmailContent

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| orderNo | String | 订单号快照 |
| gameNames | String[] | 游戏名称快照 |
| totalAmount | Money | 成交金额 |
| purchasedAt | Time | 购买时间 |

### 4.52 EmailTaskDetail

| 字段 | 类型 | 含义 / 约束 |
| --- | --- | --- |
| EmailTask 全部字段 | — | 复用 |
| content | EmailContent | 业务内容快照，不返回原始任意 payload |

## 五、用户中心与游戏目录接口

下列接口采用同一格式：权限、请求（路径/查询/请求头/请求体）、成功响应、校验与业务规则、额外业务异常。所有未列出的输入字段不作为业务参数；公共状态码和统一响应参见第二章。

### 5.1 User · 用户中心（11 个接口）

#### API-01 · 注册玩家

**`POST /auth/register`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: username:String 必填（3～30）；email:String 必填（≤254）；password:String 必填；nickname:String 可选（≤50） |
| 成功响应（data） | 201 UserProfile |
| 校验与业务规则 | 用户名采用 ASCII 字母、数字、下划线，规范化为小写；邮箱去除首尾空白并按小写比较；昵称省略则使用用户名，非空。密码至少 8 个字符、UTF-8 最大 72 字节，不裁剪或截断；BCrypt 哈希。只创建 ACTIVE PLAYER；用户名、邮箱唯一；不自动登录。注册限流。 |
| 额外业务异常 | 409 USERNAME_EXISTS / EMAIL_EXISTS；429 TOO_MANY_REQUESTS |

#### API-02 · 账户登录

**`POST /auth/login`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: identifier:String 必填；identifierType:USERNAME / EMAIL 必填；password:String 必填 |
| 成功响应（data） | 200 LoginResult |
| 校验与业务规则 | 按 identifierType 使用与注册相同的规范化规则；密码非空且不超过 72 UTF-8 字节；先检查身份标识与来源限流，再验证密码与账户状态。成功更新 lastLoginAt，签发固定有效期 JWT；旧密码校验结果不能和新认证版本拼接。错误身份、密码或禁用账户统一凭证错误；限流初值 15 分钟内 5 次失败/规范化账户标识，另按来源限制（初始 30 次/15 分钟），成功清理对应账户失败计数，不清理来源总体限制。 |
| 额外业务异常 | 401 INVALID_CREDENTIALS；429 TOO_MANY_REQUESTS；503 AUTH_SERVICE_UNAVAILABLE |

#### API-03 · 注销当前令牌

**`POST /auth/logout`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无请求体；Bearer JWT |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 将当前 jti 写入撤销名单，TTL 覆盖剩余有效期与时钟偏差；写入成功才确认。仅撤销当前 JWT；已撤销或过期凭证按统一 401 处理，不重新激活。 |
| 额外业务异常 | 503 AUTH_SERVICE_UNAVAILABLE |

#### API-04 · 查询个人资料

**`GET /me/profile`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无参数 |
| 成功响应（data） | 200 UserProfile |
| 校验与业务规则 | 只查询当前账户；不返回密码哈希、认证版本、OSS 内部 Key。 |
| 额外业务异常 | — |

#### API-05 · 修改个人资料

**`PATCH /me/profile`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: nickname:String（1～50，可选） |
| 成功响应（data） | 200 UserProfile |
| 校验与业务规则 | 只允许昵称；trim 后非空，不允许 null；邮箱、用户名、角色、密码、账户状态不在本接口修改范围。 |
| 额外业务异常 | — |

#### API-06 · 修改密码

**`PUT /me/password`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: oldPassword:String 必填；newPassword:String 必填 |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 验证旧密码；新密码满足注册规则，且不同于旧密码；密码哈希及 auth_version 在同一事务更新；并发修改须校验最新状态；成功后前端清除当前 JWT 并重新登录。 |
| 额外业务异常 | 409 PASSWORD_MISMATCH |

#### API-07 · 上传或替换头像

**`PUT /me/avatar`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | Multipart: file:File 必填 |
| 成功响应（data） | 200 AvatarResult |
| 校验与业务规则 | 图片上传规则见第十章；最大 2 MB；服务端生成唯一 OSS Key；锁定当前账户更新引用；提交后清理旧对象。 |
| 额外业务异常 | 413 FILE_TOO_LARGE；415 UNSUPPORTED_FILE_TYPE；400 INVALID_IMAGE；503 STORAGE_UNAVAILABLE |

#### API-08 · 删除头像

**`DELETE /me/avatar`** · 权限：AUTH

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无参数 |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 只清除当前账户头像引用，已为空也成功；事务提交后核实无引用并清理 OSS 对象。 |
| 额外业务异常 | — |

#### API-09 · 客户列表

**`GET /admin/users`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: keyword?（用户名/邮箱/昵称）；status:ACTIVE / DISABLED?；startAt:Time?；endAt:Time?；分页；sortBy:CREATED_AT / LAST_LOGIN_AT，默认 CREATED_AT desc |
| 成功响应（data） | 200 Page<AdminUser> |
| 校验与业务规则 | 只返回 PLAYER；日期按 createdAt 过滤；最近登录为空排在末尾；不返回敏感认证字段。 |
| 额外业务异常 | — |

#### API-10 · 客户详情

**`GET /admin/users/{userId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: userId:ID |
| 成功响应（data） | 200 AdminUser |
| 校验与业务规则 | 只查询 PLAYER；订单与行为历史通过对应后台列表筛选，不重复聚合。 |
| 额外业务异常 | 404 USER_NOT_FOUND |

#### API-11 · 启用或禁用客户

**`PATCH /admin/users/{userId}/status`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: userId:ID；Body: status:ACTIVE / DISABLED 必填 |
| 成功响应（data） | 200 AdminUser |
| 校验与业务规则 | 目标仅 PLAYER；同状态重复请求返回现状；状态实际变化时同事务递增 auth_version，重新启用不能恢复旧 JWT；不开放管理员互相禁用。 |
| 额外业务异常 | 404 USER_NOT_FOUND |

### 5.2 Catalog · 游戏目录（22 个接口）

#### API-12 · 商城首页

**`GET /store/home`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无参数 |
| 成功响应（data） | 200 HomeResult |
| 校验与业务规则 | 只返回 ON_SALE；featured 按 featuredSort 升序、ID 升序，最多 5；popular 按累计已完成授权销量降序、ID 升序，最多 10；discounted 按折扣比例降序、ID 升序，最多 10；newReleases 按发行日期降序（空值末尾）、ID 降序，最多 10。允许区块间重复。公共 Redis 缓存 2 分钟且不跨促销切换。 |
| 额外业务异常 | — |

#### API-13 · 游戏列表与搜索

**`GET /games`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: keyword?（游戏名称）；categoryIds:ID[]?；tagIds:ID[]?；minPrice:Money?；maxPrice:Money?；discountOnly:Bool?=false；freeOnly:Bool?=false；分页；sortBy:RELEASE_DATE / PRICE / SALES / NAME，默认 RELEASE_DATE desc |
| 成功响应（data） | 200 Page<GameCard> |
| 校验与业务规则 | 仅 ON_SALE；分类 OR，标签 AND，两组 AND；校验分类项存在及类型；有效售价范围含边界且 min≤max；discountOnly 为实际优惠（currentPrice<originalPrice），freeOnly 为 currentPrice=0；价格与销量排序使用实际有效价格及已完成订单销量，不按客户端值排序；空发行日期末尾。 |
| 额外业务异常 | 400 INVALID_PARAMETER / INVALID_TERM |

#### API-14 · 公开游戏详情

**`GET /games/{gameId}`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 GameDetail |
| 校验与业务规则 | 仅 ON_SALE；缓存只含公共字段。每次成功业务请求记录 VIEW，包括缓存命中；可选认证关联当前用户，否则 userId=null；不把认证声明直接当用户身份。浏览日志写入失败记录运维错误并返回服务不可用，以免将未记录请求计为成功；不计失败、未找到请求。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；503 SERVICE_UNAVAILABLE |

#### API-15 · 分类与标签查询

**`GET /taxonomy`** · 权限：PUBLIC

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: type:CATEGORY / TAG? |
| 成功响应（data） | 200 Term[] |
| 校验与业务规则 | 无 type 返回全部；按 type、sortOrder、ID 升序。只读，不泄露管理内部数据。 |
| 额外业务异常 | — |

#### API-16 · 管理商品列表

**`GET /admin/games`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: keyword?；status:GameStatus?；categoryIds:ID[]?；tagIds:ID[]?；分页；sortBy:CREATED_AT / UPDATED_AT / NAME / PRICE，默认 UPDATED_AT desc |
| 成功响应（data） | 200 Page<AdminGameCard> |
| 校验与业务规则 | 可查看四种商品状态；分类和标签筛选规则与公开列表相同；PRICE 为原价；不混入公开缓存。 |
| 额外业务异常 | 400 INVALID_TERM |

#### API-17 · 创建游戏草稿

**`POST /admin/games`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: GameWrite（name、originalPrice 必填，其余可选） |
| 成功响应（data） | 201 AdminGameDetail |
| 校验与业务规则 | 初始状态 DRAFT，禁止写入 status、销量、库存、slug 等字段；允许暂缺封面和介绍；关联分类/媒体通过独立接口维护。 |
| 额外业务异常 | — |

#### API-18 · 管理商品详情

**`GET /admin/games/{gameId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 AdminGameDetail |
| 校验与业务规则 | 返回草稿、上架、下架、归档商品及全部媒体、分类项；不再单独提供媒体查询接口。 |
| 额外业务异常 | 404 GAME_NOT_FOUND |

#### API-19 · 修改商品属性及推荐

**`PATCH /admin/games/{gameId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID；Body: GameWrite（至少一项） |
| 成功响应（data） | 200 AdminGameDetail |
| 校验与业务规则 | 归档商品不可修改；featuredSort=null 取消推荐；正整数表示顺序，不要求全局唯一。原价调整锁定商品，验证当前及未来有效的启用促销。上架商品修改后仍须满足上架必要信息；事务提交后使缓存失效。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT / PROMOTION_PRICE_INVALID / REQUIRED_MEDIA_MISSING |

#### API-20 · 上架或下架商品

**`PATCH /admin/games/{gameId}/status`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID；Body: status:ON_SALE / OFF_SALE 必填 |
| 成功响应（data） | 200 AdminGameDetail |
| 校验与业务规则 | 锁定游戏；DRAFT→ON_SALE、ON_SALE→OFF_SALE、OFF_SALE→ON_SALE；同状态返回现状。上架至少具备非空名称、合法原价、非空简介及封面；其他展示字段按页面需求可空。归档不通过本接口。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT / REQUIRED_MEDIA_MISSING / GAME_INFORMATION_INCOMPLETE |

#### API-21 · 完整替换分类及标签

**`PUT /admin/games/{gameId}/terms`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID；Body: categoryIds:ID[] 必填；tagIds:ID[] 必填 |
| 成功响应（data） | 200 AdminGameDetail |
| 校验与业务规则 | 两数组均可为空，分别最多 20 个，无重复；存在且类型正确；锁定商品并事务替换关联；归档商品仅允许解除已有分类/标签关联，不得新增（便于清理无效分类项）；与分类项删除竞争由事务与外键保护。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；400 INVALID_TERM；409 GAME_STATE_CONFLICT / TERM_IN_USE |

#### API-22 · 归档游戏

**`DELETE /admin/games/{gameId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 null |
| 校验与业务规则 | DRAFT 或 OFF_SALE→ARCHIVED；ON_SALE 必须先下架；ARCHIVED 重复归档成功；锁定商品。保留历史记录、媒体、权益，不物理删除、不提供恢复。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT |

#### API-23 · 分类项管理列表

**`GET /admin/taxonomy`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: type:CATEGORY / TAG?；keyword?；分页；sortBy:SORT_ORDER / NAME / CREATED_AT，默认 SORT_ORDER asc |
| 成功响应（data） | 200 Page<AdminTerm> |
| 校验与业务规则 | 可按类型及名称筛选；返回关联游戏数辅助管理员判断删除影响。 |
| 额外业务异常 | — |

#### API-24 · 新增分类项

**`POST /admin/taxonomy`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: name:String 必填（1～50）；type:CATEGORY / TAG 必填；sortOrder:Int?=0 |
| 成功响应（data） | 201 AdminTerm |
| 校验与业务规则 | 名称 trim 后非空；sortOrder 非负且不超过 INT 上限；同类型名称唯一。 |
| 额外业务异常 | 409 TERM_NAME_EXISTS |

#### API-25 · 修改分类项

**`PATCH /admin/taxonomy/{termId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: termId:ID；Body: name:String?（1～50）；sortOrder:Int? |
| 成功响应（data） | 200 AdminTerm |
| 校验与业务规则 | 至少一项；不接受 type 变更或 null；保持同类型唯一性；影响关联游戏及首页缓存。 |
| 额外业务异常 | 404 TERM_NOT_FOUND；409 TERM_NAME_EXISTS |

#### API-26 · 删除无引用分类项

**`DELETE /admin/taxonomy/{termId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: termId:ID |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 限制性删除：仍被任何游戏（含归档）引用则拒绝；先解除关联再删除。归档商品的分类关联可由管理员通过 terms 接口仅解除现有分类项，不能新增或修改其他信息（参见 terms 接口）。并发由外键最终保护。 |
| 额外业务异常 | 404 TERM_NOT_FOUND；409 TERM_IN_USE |

#### API-27 · 促销列表

**`GET /admin/promotions`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: gameId:ID?；keyword?（活动名）；enabled:Bool?；phase:UPCOMING / ACTIVE / ENDED / DISABLED?；分页；sortBy:START_AT / END_AT / CREATED_AT，默认 START_AT desc |
| 成功响应（data） | 200 Page<AdminPromotion> |
| 校验与业务规则 | 列表返回全部编辑所需字段，含游戏名称和状态；phase 由当前时间及 enabled 计算，ACTIVE 代表启用且处于时间区间，实际价格生效还要求游戏在售。 |
| 额外业务异常 | — |

#### API-28 · 创建游戏促销

**`POST /admin/promotions`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: gameId:ID 必填；name:String 必填（1～100）；salePrice:Money 必填；startAt:Time、endAt:Time 必填；enabled:Bool?=true |
| 成功响应（data） | 201 AdminPromotion |
| 校验与业务规则 | 锁定所属游戏；归档禁止新增；startAt<endAt；新活动结束时间必须晚于当前时间；有效及未来启用促销价格不高于原价；已启用区间不得重叠，允许首尾相接。提交后失效缓存。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT / PROMOTION_OVERLAP / PROMOTION_PRICE_INVALID |

#### API-29 · 编辑、启用或停用促销

**`PATCH /admin/promotions/{promotionId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: promotionId:ID；Body: name:String?；salePrice:Money?；startAt:Time?；endAt:Time?；enabled:Bool? |
| 成功响应（data） | 200 AdminPromotion |
| 校验与业务规则 | 不允许更换 gameId；字段约束与新增相同；锁定所属游戏后读取活动当前值，按合并后值校验冲突。已结束活动不追溯改写价格或区间，不重新启用；允许停用，历史保留。归档商品只允许停用现有活动。 |
| 额外业务异常 | 404 PROMOTION_NOT_FOUND；409 GAME_STATE_CONFLICT / PROMOTION_STATE_CONFLICT / PROMOTION_OVERLAP / PROMOTION_PRICE_INVALID |

#### API-30 · 新增游戏媒体

**`POST /admin/games/{gameId}/media`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID；Multipart: file:File 必填；mediaType:COVER / HERO / SCREENSHOT 必填；sortOrder:Int 必填 |
| 成功响应（data） | 201 Media |
| 校验与业务规则 | 最大 10 MB；主图排序固定 0，截图排序非负；位置唯一；归档不可新增；同位置已有主图使用替换接口。先上传后锁定游戏并登记，失败补偿。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT / MEDIA_POSITION_CONFLICT；413 FILE_TOO_LARGE；415 UNSUPPORTED_FILE_TYPE；400 INVALID_IMAGE；503 STORAGE_UNAVAILABLE |

#### API-31 · 替换媒体文件

**`PUT /admin/games/{gameId}/media/{mediaId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID、mediaId:ID；Multipart: file:File 必填 |
| 成功响应（data） | 200 Media |
| 校验与业务规则 | 媒体须属于该游戏；保持 ID、媒体类型、排序不变；归档不可替换；最大 10 MB；新 Key 不覆盖旧 Key；锁定游戏与媒体引用，提交后清理实际旧对象。 |
| 额外业务异常 | 404 GAME_NOT_FOUND / MEDIA_NOT_FOUND；409 GAME_STATE_CONFLICT；413 FILE_TOO_LARGE；415 UNSUPPORTED_FILE_TYPE；400 INVALID_IMAGE；503 STORAGE_UNAVAILABLE |

#### API-32 · 完整调整截图顺序

**`PUT /admin/games/{gameId}/media/order`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID；Body: mediaIds:ID[] 必填 |
| 成功响应（data） | 200 Media[]（全部截图，按新顺序） |
| 校验与业务规则 | 必须恰好包含当前游戏全部截图，无重复，空数组仅当没有截图；主图不参与排序；锁定游戏后重新核对集合；事务内以不冲突的临时位置或等效方式重排为 0..n-1；归档禁止。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_STATE_CONFLICT / MEDIA_SET_CHANGED / MEDIA_POSITION_CONFLICT |

#### API-33 · 删除媒体

**`DELETE /admin/games/{gameId}/media/{mediaId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID、mediaId:ID |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 核实资源归属，锁定游戏；归档保留资源；在售商品必要封面不能删除；删除引用提交后清理无引用 OSS 对象，失败记录待清理日志。 |
| 额外业务异常 | 404 GAME_NOT_FOUND / MEDIA_NOT_FOUND；409 GAME_STATE_CONFLICT / REQUIRED_MEDIA_MISSING |

## 六、交易中心与游戏收藏接口

### 6.1 Trade · 交易中心（13 个接口）

#### API-34 · 查看购物车

**`GET /me/cart`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无参数 |
| 成功响应（data） | 200 CartResult |
| 校验与业务规则 | 按添加时间倒序、ID 倒序；保留不可购买条目及原因，合计仅可购买条目；价格不锁定，最终报价从 MySQL 重算；不得从公共缓存推断拥有状态。 |
| 额外业务异常 | — |

#### API-35 · 加入购物车

**`PUT /me/cart/items/{gameId}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 CartItem |
| 校验与业务规则 | 锁定游戏，检查在售、未拥有；已存在且仍可购买返回原条目；不设置数量、不自动删除愿望单。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_UNAVAILABLE / GAME_ALREADY_OWNED |

#### API-36 · 移除购物车条目

**`DELETE /me/cart/items/{gameId}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 仅删除当前玩家对应条目；不存在也成功；无需商品仍在售。 |
| 额外业务异常 | — |

#### API-37 · 清空购物车

**`DELETE /me/cart/items`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | 无参数 |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 仅当前玩家；空购物车也成功；不取消已经创建的订单、不影响权益。 |
| 额外业务异常 | — |

#### API-38 · 取得结算报价

**`POST /me/checkout/quote`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Body: gameIds:ID[] 必填（1～50） |
| 成功响应（data） | 200 Quote |
| 校验与业务规则 | 支持购物车选中项及立即购买；无需游戏已在购物车；不创建订单、不保存报价 Token、不锁定持续价格。使用同一报价时点从 MySQL 读取价格和可购买性；游戏不可购买则拒绝整体报价并返回冲突项。 |
| 额外业务异常 | 409 GAME_UNAVAILABLE / GAME_ALREADY_OWNED（data: PurchaseConflicts）；400 INVALID_PARAMETER |

#### API-39 · 创建订单

**`POST /me/orders`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Header: Idempotency-Key 必填；Body: items:ConfirmedItem[] 必填（1～50） |
| 成功响应（data） | 201 OrderDetail；相同请求重放 200 OrderDetail |
| 校验与业务规则 | 按第八章幂等及价格契约处理。先识别已有请求，重放不重新计价；新请求锁定游戏并逐项校验；确认价变化不创建订单，返回最新报价；事务内创建订单和明细、锁价 30 分钟，不提前清理购物车。 |
| 额外业务异常 | 409 IDEMPOTENCY_CONFLICT；409 PRICE_CHANGED（data: Quote）；409 GAME_UNAVAILABLE / GAME_ALREADY_OWNED（data: PurchaseConflicts） |

#### API-40 · 个人订单列表

**`GET /me/orders`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: status:OrderStatus?；orderNo:String?（精确匹配，≤40）；startAt:Time?；endAt:Time?；分页；sortBy:CREATED_AT，默认 desc |
| 成功响应（data） | 200 Page<OrderSummary> |
| 校验与业务规则 | 仅当前玩家；按创建时间筛选；返回真实持久化状态、expiresAt 和当前 payable；不修改历史订单。 |
| 额外业务异常 | — |

#### API-41 · 个人订单详情

**`GET /me/orders/{orderNo}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: orderNo:String（1～40） |
| 成功响应（data） | 200 OrderDetail |
| 校验与业务规则 | 验证订单归属；明细使用历史快照，返回支付流水（若存在）及当前可支付状态；已过期未取消仍返回 PENDING、payable=false。 |
| 额外业务异常 | 404 ORDER_NOT_FOUND |

#### API-42 · 模拟支付与自动授权

**`POST /me/orders/{orderNo}/pay`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: orderNo:String（1～40）；无请求体 |
| 成功响应（data） | 200 PaymentResult |
| 校验与业务规则 | 不接收金额、userId、支付流水或支付成功标识。先核对归属与状态；COMPLETED 重放原流水；PENDING 锁定订单及商品，核实期限、在售、权益；服务端模拟支付，零元自动 FREE_CLAIM；全事务提交后返回。明确失败不产生支付记录。详见第八章。 |
| 额外业务异常 | 404 ORDER_NOT_FOUND；409 ORDER_EXPIRED / ORDER_STATE_CONFLICT / GAME_UNAVAILABLE / GAME_ALREADY_OWNED；422 PAYMENT_FAILED；503 SERVICE_UNAVAILABLE |

#### API-43 · 取消订单

**`POST /me/orders/{orderNo}/cancel`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: orderNo:String（1～40）；无请求体 |
| 成功响应（data） | 200 OrderDetail |
| 校验与业务规则 | PENDING 在订单锁下取消，CANCELLED 重放当前结果，COMPLETED 拒绝；不撤销已获得权益，不清空购物车。 |
| 额外业务异常 | 404 ORDER_NOT_FOUND；409 ORDER_STATE_CONFLICT |

#### API-44 · 后台订单列表

**`GET /admin/orders`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: orderNo:String?（≤40，精确）；userId:ID?；status:OrderStatus?；startAt:Time?；endAt:Time?；分页；sortBy:CREATED_AT / COMPLETED_AT / TOTAL_AMOUNT，默认 CREATED_AT desc |
| 成功响应（data） | 200 Page<AdminOrderSummary> |
| 校验与业务规则 | 时间筛选按 createdAt；completedAt 空值末尾；可查询历史及禁用客户订单；只读，不提供任意修改状态。 |
| 额外业务异常 | — |

#### API-45 · 后台订单详情

**`GET /admin/orders/{orderNo}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: orderNo:String（1～40） |
| 成功响应（data） | 200 AdminOrderDetail |
| 校验与业务规则 | 返回历史订单明细、客户摘要、成功支付流水、确认邮件状态摘要；通过只读查询获取通知状态，不反向执行邮件或支付。 |
| 额外业务异常 | 404 ORDER_NOT_FOUND |

#### API-46 · 批量个人游戏状态

**`GET /me/game-states`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: gameIds:ID[] 必填（1～100） |
| 成功响应（data） | 200 GameState[] |
| 校验与业务规则 | 归 Trade 只读聚合，调用 Library 查询 owned/wishlisted，Trade 查询 inCart；保持输入顺序；对不存在 ID 返回三项 false，不暴露非公开商品信息；不进入公共缓存。 |
| 额外业务异常 | — |

### 6.2 Library · 游戏收藏（5 个接口）

#### API-47 · 个人游戏库

**`GET /me/library`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: keyword?（当前游戏名）；categoryIds:ID[]?；分页；sortBy:ACQUIRED_AT / NAME，默认 ACQUIRED_AT desc |
| 成功响应（data） | 200 Page<LibraryItem> |
| 校验与业务规则 | 权益表为权威；可展示下架及归档的已购游戏；分类按当前关联 OR 匹配，类型校验；不因商品状态过滤已有权益。 |
| 额外业务异常 | 400 INVALID_TERM |

#### API-48 · 已购游戏详情

**`GET /me/library/{gameId}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 LibraryDetail |
| 校验与业务规则 | 必须拥有该游戏；支持下架及归档；不显示购买入口、不提供下载或真实授权密钥。定义为游戏库访问，不计入商城 VIEW 统计。 |
| 额外业务异常 | 404 GAME_NOT_FOUND |

#### API-49 · 个人愿望单

**`GET /me/wishlist`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: 分页；sortBy:CREATED_AT / PRICE，默认 CREATED_AT desc |
| 成功响应（data） | 200 Page<WishlistItem> |
| 校验与业务规则 | 保留不可购买条目，价格按当前有效售价；已下架展示不可购买、当前价格为空，排序空值末尾；购买成功清理已购收藏。 |
| 额外业务异常 | — |

#### API-50 · 收藏游戏

**`PUT /me/wishlist/items/{gameId}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 WishlistItem |
| 校验与业务规则 | 锁定游戏，校验在售且未拥有；重复收藏返回原记录；不保存价格快照；加入购物车复用 Trade 接口。 |
| 额外业务异常 | 404 GAME_NOT_FOUND；409 GAME_UNAVAILABLE / GAME_ALREADY_OWNED |

#### API-51 · 取消收藏

**`DELETE /me/wishlist/items/{gameId}`** · 权限：PLAYER

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: gameId:ID |
| 成功响应（data） | 200 null |
| 校验与业务规则 | 仅删除当前用户对应关系；不存在也成功，不影响购物车和权益。 |
| 额外业务异常 | — |

## 七、运营管理与通知中心接口

### 7.1 Operation · 运营管理（4 个接口）

报表 timezone 接受有效 IANA 时区名称；默认 Asia/Shanghai。startDate 与 endDate 必须成对提供，使用报表时区自然日的左闭右开区间转换为 UTC；默认包含今日及此前 6 日。上限 366 个自然日。统计基于已完成模拟订单，零元订单计入销量与成交订单数但不增加成交额。

#### API-52 · 运营总览

**`GET /admin/statistics/overview`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: startDate:Date?；endDate:Date?；timezone:String?（默认 Asia/Shanghai） |
| 成功响应（data） | 200 Overview |
| 校验与业务规则 | 默认最近 7 个自然日（包含当前日，endDate 为次日）；日期须成对提供，跨度 1～366 日；范围内模拟成交额、成交订单数、游戏销量；注册玩家总数、在售游戏数为当前全量，不受日期筛选。 |
| 额外业务异常 | — |

#### API-53 · 销售综合报表

**`GET /admin/statistics/sales-report`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: startDate:Date?；endDate:Date?；timezone:String?；limit:Int?=10（1～50） |
| 成功响应（data） | 200 SalesReport |
| 校验与业务规则 | 范围规则同 overview；按 completedAt 聚合；趋势补齐零值自然日，排名按销量降序、游戏 ID 升序，limit 仅限制游戏排行；分类按当前 CATEGORY 关系，允许重复归类，不将分类总额相加当总成交额。 |
| 额外业务异常 | — |

#### API-54 · 游戏浏览热度

**`GET /admin/statistics/browse-ranking`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: startDate:Date?；endDate:Date?；timezone:String?；limit:Int?=10（1～50） |
| 成功响应（data） | 200 BrowseReport |
| 校验与业务规则 | 范围规则同 overview；按 VIEW createdAt 聚合；按浏览次数降序、游戏 ID 升序；含游客与玩家浏览，指标为成功详情请求次数，不代表 UV。 |
| 额外业务异常 | — |

#### API-55 · 行为日志列表

**`GET /admin/activity-logs`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: userId:ID?；gameId:ID?；actionType:VIEW / PURCHASE?；startAt:Time?；endAt:Time?；分页；sortBy:CREATED_AT，默认 desc |
| 成功响应（data） | 200 Page<ActivityLog> |
| 校验与业务规则 | 按行为时间筛选；游客 userId、username 可空；购买来源明细关联订单号；不开放客户端上报购买行为；不暴露 IP、令牌或密码。 |
| 额外业务异常 | — |

### 7.2 Notification · 通知中心（3 个接口）

#### API-56 · 邮件任务列表

**`GET /admin/email-tasks`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Query: orderNo:String?（≤40）；status:EmailStatus?；startAt:Time?；endAt:Time?；分页；sortBy:CREATED_AT / UPDATED_AT，默认 CREATED_AT desc |
| 成功响应（data） | 200 Page<EmailTask> |
| 校验与业务规则 | 按任务创建时间筛选；管理员可查看业务邮件状态及脱敏错误，不返回 claimToken、原始异常堆栈、SMTP 凭证。 |
| 额外业务异常 | — |

#### API-57 · 邮件任务详情

**`GET /admin/email-tasks/{taskId}`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: taskId:ID |
| 成功响应（data） | 200 EmailTaskDetail |
| 校验与业务规则 | 展示邮件任务业务摘要及内容快照的安全字段；SENT 仅表示 SMTP 已接受。 |
| 额外业务异常 | 404 EMAIL_TASK_NOT_FOUND |

#### API-58 · 人工安排失败邮件重发

**`POST /admin/email-tasks/{taskId}/retry`** · 权限：ADMIN

| 契约项 | 内容 |
| --- | --- |
| 请求 | Path: taskId:ID；无请求体 |
| 成功响应（data） | 200 EmailTask |
| 校验与业务规则 | 仅 FAILED，原子条件更新同一任务为 PENDING，重置有限重试周期及占用字段，不重新支付或授权；收件人与内容不可更改；不等待 SMTP。人工重发按任务和管理员限流（初值同一任务每 15 分钟 1 次、同一管理员每 15 分钟 10 次）；并发只允许一个成功。 |
| 额外业务异常 | 404 EMAIL_TASK_NOT_FOUND；409 EMAIL_TASK_STATE_CONFLICT；429 TOO_MANY_REQUESTS |

## 八、核心交易接口与一致性契约

### 8.1 结算与价格确认

```mermaid
sequenceDiagram
    participant V as Vue
    participant T as Trade
    participant C as Catalog
    participant D as MySQL
    V->>T: POST /me/checkout/quote（gameIds）
    T->>C: 读取当前商品与价格
    C->>D: 查询权威数据
    T-->>V: Quote
    V->>V: 玩家确认逐款游戏报价
    V->>T: POST /me/orders（Idempotency-Key + items）
    T->>D: 检查已有幂等请求
    alt 已创建且内容相同
        T-->>V: 200 原订单当前状态与历史快照
    else 新请求
        T->>D: 按游戏 ID 顺序锁定并重新校验
        alt 价格变化
            T-->>V: 409 PRICE_CHANGED + 最新 Quote
        else 价格一致且可购买
            T->>D: 事务写入订单及明细
            T-->>V: 201 OrderDetail
        end
    end
```

报价请求：

```json
{"gameIds":["2001","2002"]}
```

报价 data 示例：

```json
{
  "items":[
    {"gameId":"2001","gameName":"Elden Ring","originalPrice":"298.00","finalPrice":"198.00"},
    {"gameId":"2002","gameName":"Hades","originalPrice":"80.00","finalPrice":"40.00"}
  ],
  "originalAmount":"378.00",
  "discountAmount":"140.00",
  "totalAmount":"238.00"
}
```

创建订单请求头示例：`Idempotency-Key: checkout-a001`。

```json
{"items":[{"gameId":"2001","confirmedPrice":"198.00"},{"gameId":"2002","confirmedPrice":"40.00"}]}
```

同一订单最多 50 款游戏，游戏 ID 不重复；总成交价不超过 DECIMAL(12,2) 范围。原价合计及优惠合计动态计算，不新增数据库字段。报价不锁价，不保存报价表、报价 Token 或 Redis 报价会话。新建订单时按游戏 ID 升序锁定商品，使用当前读，以同一业务时间核实商品、促销与权益。比较的是**游戏集合和逐款确认成交价**，即使总金额不变、单款价格变化也拒绝下单。若全部可购买但价格变化，返回最新 Quote，不创建订单；若存在下架或已有权益则返回 PurchaseConflicts，优先不可购买冲突（存在 GAME_UNAVAILABLE 时用该码，否则 GAME_ALREADY_OWNED），不得自动删掉冲突项继续成交。

`PRICE_CHANGED` 错误示例（假定第二款价格不变）：

```json
{
  "code":"PRICE_CHANGED",
  "message":"商品价格已变化，请重新确认",
  "data":{
    "items":[
      {"gameId":"2001","gameName":"Elden Ring","originalPrice":"298.00","finalPrice":"218.00"},
      {"gameId":"2002","gameName":"Hades","originalPrice":"80.00","finalPrice":"40.00"}
    ],
    "originalAmount":"378.00","discountAmount":"120.00","totalAmount":"258.00"
  },
  "requestId":"req-a8f21a"
}
```

### 8.2 创建订单幂等性

幂等键限制为 1～64 个 ASCII 字符，允许字母、数字、连字符、下划线；统一使用小写（拒绝非规范形式），避免数据库排序规则与业务比较不一致。推荐客户端使用随机 UUID 等难碰撞标识。唯一性作用域为当前玩家与该键组合，对应 orders 的 UK(user_id, request_id)。

| 场景 | 结果 |
| --- | --- |
| 新键、合法请求 | 201，创建订单及明细 |
| 已存在键、规范化游戏集合及逐款确认价相同 | 200，返回原订单当前状态与不可变快照，不重新计价 |
| 已存在键、请求内容不同 | 409 IDEMPOTENCY_CONFLICT |
| 创建响应丢失 | 客户端使用相同键及完全相同请求体重试 |
| 玩家调整购买内容或重新确认报价 | 新幂等键 |
| 已完成、取消或超时的已有订单重放 | 返回原订单，不新建，不恢复终态 |

请求比较基于排序后的游戏 ID 和精确金额，不依赖数组原顺序。并发唯一约束冲突后先回滚失败事务，再查询已存在订单并比较请求；不在已失败事务内继续写入。校验未通过且未创建订单，不占用持久化幂等键；前端重新确认业务请求仍生成新键。无须新增幂等记录表。

### 8.3 支付、取消与超时

订单有效期暂定 30 分钟，`now < expiresAt` 才允许新支付。有效订单按创建时快照支付，不因促销结束、原价修改而重新计价；支付前商品仍须在售，且玩家未拥有。`payable` 是查询时展示提示，不是支付授权保证。

```mermaid
stateDiagram-v2
    [*] --> PENDING: 创建订单
    PENDING --> COMPLETED: 支付及授权提交
    PENDING --> CANCELLED: 主动取消或超时
    PENDING --> PENDING: 明确模拟失败或回滚
    COMPLETED --> [*]
    CANCELLED --> [*]
```

```mermaid
flowchart TD
    P[模拟支付请求] --> A[锁定订单并核对归属]
    A --> B{持久化状态}
    B -->|COMPLETED| C[返回原成功流水]
    B -->|CANCELLED| D[409 状态冲突]
    B -->|PENDING| E[按游戏 ID 升序锁定商品]
    E --> F{期限、商品、权益合法?}
    F -->|否| G[拒绝支付或提交超时取消]
    F -->|是| H{服务端模拟结果成功?}
    H -->|否| I[422 保持 PENDING]
    H -->|是| J[登记支付流水]
    J --> K[发放全部权益]
    K --> L[记录购买日志及清理已购条目]
    L --> M[更新订单完成并登记邮件任务]
    M --> N{事务提交}
    N -->|成功| O[200 PaymentResult]
    N -->|失败| Q[全部回滚]
    O --> R[后台异步发送邮件]
```

- 先验证订单归属，再处理状态；已完成重放不重新验证当前商品售价或下架状态，不产生新流水。
- 支付、主动取消、超时任务统一争用订单行锁；获得商品锁后再次判断期限。超时拒绝后确保取消提交，或交独立超时任务处理；不将未提交的取消冒充已取消。查询可显示 PENDING + payable=false，不能据此继续支付。
- 管理员修改价格、上架、下架、归档、促销，以及购物车/愿望单新增遵守 S1.2 商品锁定规则；锁顺序为订单（如涉及）→ 游戏 ID 升序 → 关联记录，使用当前读。数据库权益 UK(user_id,game_id) 和 UK(order_item_id) 是最终防线；同一订单支付 UK(order_id) 防重复流水。
- 支付流水、全部权益、购买日志、对应购物车及愿望单清理、订单完成、邮件任务同一 MySQL 本地事务；任何核心步骤失败全部回滚。禁止独立提交某一模块写入，禁止部分成交。死锁等错误仅在整笔回滚后有限重试或提示重试。
- 零元订单自动使用 FREE_CLAIM，仍完成相同交易及授权；模拟结果由服务端控制，测试失败通过受控测试环境，不开放公网操纵参数。
- SMTP、OSS 网络操作与 Redis 缓存失效不属于 MySQL 写入事务。交易提交后使热门、统计缓存按需失效；邮件失败不改变订单和权益。

支付成功 data 示例：

```json
{
  "orderNo":"ARC202612040001",
  "paymentNo":"PAY202612040001",
  "paymentMethod":"MOCK_PAYMENT",
  "amount":"238.00",
  "status":"COMPLETED",
  "completedAt":"2026-12-04T12:05:00Z",
  "grantedGameIds":["2001","2002"]
}
```

### 8.4 网络异常的前端恢复

| 情况 | 前端处理 |
| --- | --- |
| 明确 PAYMENT_FAILED | 保持待支付，允许重试同一订单 |
| ORDER_EXPIRED | 重新结算，不继续原订单支付 |
| GAME_ALREADY_OWNED / GAME_UNAVAILABLE | 提示冲突商品，取消旧订单或等待超时，重新选择 |
| 创建订单结果未知 | 复用原 Idempotency-Key 及原请求重放，不生成新键 |
| 支付响应丢失、连接中断、500/503 等结果不明 | GET 原订单详情；不得直接认定失败或创建新订单 |
| 查询为 COMPLETED | 展示原成功结果 |
| 查询为 PENDING 且 payable=true | 可重试同一订单的 pay 接口 |
| 查询为 PENDING 但不可支付 | 根据期限、商品状态提示重新结算或取消 |
| 查询为 CANCELLED | 不重试支付 |
| 查询本身失败 | 明示结果暂无法确认，保留订单号，允许重新查询 |

## 九、商品、促销、运营与通知边界

### 9.1 商品管理状态及价格

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> ON_SALE: 上架
    DRAFT --> ARCHIVED: 归档
    ON_SALE --> OFF_SALE: 下架
    OFF_SALE --> ON_SALE: 再上架
    OFF_SALE --> ARCHIVED: 归档
```

归档保留历史订单及已有权益，不使用全局逻辑删除过滤。分类关联的解除例外仅用于清理已归档商品上的旧分类项；不恢复商品、不新增关系、不影响历史交易。后台商品 PATCH 接口合并 featuredSort；媒体列表合并管理详情；促销列表返回全部编辑字段，启停并入 PATCH，不再提供独立促销详情及启停路径。

有效促销满足 enabled=true、startAt≤当前时间<endAt 且游戏在售。已启用区间不重叠；促销原价关系及商品修改在同一商品锁规则下检查。历史订单和已结束活动不追溯改写。公开折扣筛选只看实际价格优惠，不将 ON_SALE 当作促销筛选。所有影响游戏或首页显示的更新在提交后删除相关 Redis 缓存；游戏详情默认 5 分钟、首页 2 分钟，不跨已知促销切换。并发回填旧缓存及失效失败接受有限最终一致，结算始终读取权威数据。

### 9.2 运营口径

所有时间范围查询按 UTC 边界执行，报表自然日按 timezone 转换。销量为已完成订单的游戏明细数，成交额为对应订单/明细成交价合计，不是真实经营收入。销售总览的玩家与在售数为当前总数；零元领取计入销量及成交单数。分类报表使用当前 CATEGORY 关联，多分类可重复归类，变更分类会影响历史分类统计，不保存额外历史快照。未归类商品仍计入总成交额和游戏排行。浏览热度为成功商城详情业务请求次数，包括游客及缓存命中；不是 UV 或真实停留时间。后台报表默认直接查询 MySQL，确有需求再缓存，Key 包含全部范围、时区及筛选维度，初始 TTL 1 分钟。

### 9.3 邮件任务及人工重发

```mermaid
stateDiagram-v2
    [*] --> PENDING: 交易事务登记
    PENDING --> SENDING: 后台原子领取
    SENDING --> SENT: SMTP 接受
    SENDING --> PENDING: 可重试失败或占用超时
    SENDING --> FAILED: 重试耗尽或不可重试错误
    FAILED --> PENDING: 管理员人工安排
    SENT --> [*]
```

任务保存收件邮箱和订单内容快照；交易内唯一登记，同订单同类型最多一条。后台任务设置 claim_token/lease_until 后提交领取事务，再调用 SMTP；状态更新核对占用标识，旧线程不能覆盖新处理结果。首次发送加最多 3 次自动重试，间隔初始为 1、5、15 分钟；领取重试时消耗预算，异常退出也受到预算限制。SENT 只表示 SMTP 接受，不代表邮件已被阅读或进入收件箱，极端情况下仍可能重复发送。

人工重发仅对 FAILED 任务原子安排新有限周期，重置 retry_count、nextRetryAt 及占用字段（内部存储名对应数据库），保留脱敏错误供排查，复用原 ID 与原收件人，不接受任意地址和内容，不等待发送结束。未验证邮箱存在误投和滥用风险：注册、订单及人工重发限流；后台发送按收件地址及全局频率控制（达到预算时推迟任务领取，不丢弃已登记通知），SMTP 凭证仅服务端保管。邮件供应商、额度与具体发送速率在部署前确定；不增加邮箱验证、密码找回或任意发送邮件接口。

## 十、OSS 上传与文件安全契约

仅 OSS，开发和生产均采用独立 Bucket 或前缀与最小权限凭证。文件上传归属明确的业务接口，不开放通用上传、任意 Key 删除接口。

| 项目 | 初始规则 |
| --- | --- |
| 类型 | JPEG、PNG、WebP（实际内容检测并成功解码） |
| 游戏图 | 文件 ≤ 10 MiB（10×1024² 字节） |
| 头像 | 文件 ≤ 2 MiB（2×1024² 字节） |
| 解码限制 | 单边 ≤ 8192 像素且总像素 ≤ 3200 万；头像单边 ≤ 2048；拒绝不满足的文件 |
| 文件名 | 后端生成唯一对象 Key；不信任原文件名、扩展名或客户端 MIME |
| 归属 | 管理员指定游戏媒体、当前账户自身头像；路径中的 mediaId 必须归属 gameId |
| 响应 | 返回访问 URL，不返回 OSS 密钥、原始存储凭证 |

限制 Nginx 和 Spring Boot 的 multipart 请求总体大小，允许必要封装开销，并在业务层验证单文件上限。禁止 SVG、可执行文件、压缩包、游戏安装包及任意远程 URL 导入。图片使用有权使用的素材；不分发真实游戏安装文件。

```mermaid
flowchart TD
    A[验证权限、格式、大小与解码限制] --> B[生成唯一 Key 并上传 OSS]
    B --> C{上传成功?}
    C -->|否| D[明确错误，不改变原资源]
    C -->|是| E[事务锁定实际业务引用并更新]
    E --> F{提交结果}
    F -->|确定失败| G[补偿删除新对象]
    F -->|不确定| H[重新查询权威引用再决定清理]
    F -->|成功| I[失效相关缓存]
    I --> J[确认旧对象无引用后清理]
    J --> K[失败记录待清理日志]
```

替换时不直接覆盖原 Key；删除先提交数据库引用变更，再确认商品媒体及头像不存在其他引用，考虑签名 URL/缓存的短期使用期后清理。OSS 不可用时返回 STORAGE_UNAVAILABLE，不切换本地持久化；展示降级占位图。截图完整排序在商品锁下验证集合，采用避免唯一位置冲突的事务操作；封面与宣传图固定位置 0。上架商品必要封面不允许删除，归档商品保留图片。

## 十一、统一错误码字典

业务错误码稳定，新增错误码须同步前端处理契约。下表未要求每个接口返回所有错误，仅在对应异常情形使用。

| code | HTTP | 含义 | data |
| --- | --- | --- | --- |
| SUCCESS | 200/201 | 成功 | data 为对应模型或 null |
| INVALID_PARAMETER | 400 | 参数、类型、长度、格式或请求结构无效 | ValidationErrors? |
| INVALID_TERM | 400 | 分类项不存在、类型错误、筛选重复 | ValidationErrors? |
| INVALID_IMAGE | 400 | 图片无法解码或尺寸超限 | null |
| INVALID_CREDENTIALS | 401 | 登录凭证错误或不可登录 | null |
| UNAUTHENTICATED | 401 | 受保护请求未携带凭证 | null |
| TOKEN_INVALID | 401 | 签名、算法或声明非法 | null |
| TOKEN_EXPIRED | 401 | 令牌已过期 | null |
| TOKEN_REVOKED | 401 | 令牌已撤销 | null |
| TOKEN_INVALIDATED | 401 | 认证版本不一致 | null |
| ACCOUNT_DISABLED | 401 | 已签发令牌对应账户禁用 | null |
| ACCESS_DENIED | 403 | 有效身份缺少角色权限 | null |
| USER_NOT_FOUND | 404 | 客户不存在或非玩家 | null |
| GAME_NOT_FOUND | 404 | 游戏不存在或不可访问 | null |
| ORDER_NOT_FOUND | 404 | 订单不存在或不属于当前用户 | null |
| TERM_NOT_FOUND | 404 | 分类项不存在 | null |
| MEDIA_NOT_FOUND | 404 | 媒体不存在或不属于指定游戏 | null |
| PROMOTION_NOT_FOUND | 404 | 活动不存在 | null |
| EMAIL_TASK_NOT_FOUND | 404 | 邮件任务不存在 | null |
| USERNAME_EXISTS | 409 | 用户名已注册 | null |
| EMAIL_EXISTS | 409 | 邮箱已注册 | null |
| PASSWORD_MISMATCH | 409 | 修改密码时原密码不正确 | null |
| GAME_STATE_CONFLICT | 409 | 商品状态禁止操作 | null |
| GAME_INFORMATION_INCOMPLETE | 409 | 上架必要信息不足 | null |
| REQUIRED_MEDIA_MISSING | 409 | 必要封面缺失或禁止删除 | null |
| GAME_UNAVAILABLE | 409 | 商品不可购买 | PurchaseConflicts（报价/下单/支付）或 null（单游戏关系操作） |
| GAME_ALREADY_OWNED | 409 | 已有游戏权益 | PurchaseConflicts（报价/下单/支付）或 null（单游戏关系操作） |
| PRICE_CHANGED | 409 | 逐款报价变化 | Quote |
| PROMOTION_OVERLAP | 409 | 启用促销区间重叠 | null |
| PROMOTION_PRICE_INVALID | 409 | 促销价与原价冲突 | null |
| PROMOTION_STATE_CONFLICT | 409 | 已结束活动禁止追溯修改或重新启用 | null |
| TERM_NAME_EXISTS | 409 | 同类型分类项名称已存在 | null |
| TERM_IN_USE | 409 | 分类项仍被引用或关联并发冲突 | null |
| MEDIA_POSITION_CONFLICT | 409 | 媒体位置重复 | null |
| MEDIA_SET_CHANGED | 409 | 截图集合已变化或排序集合不完整 | null |
| ORDER_EXPIRED | 409 | 待支付订单已超时 | null |
| ORDER_STATE_CONFLICT | 409 | 订单状态不允许操作 | null |
| IDEMPOTENCY_CONFLICT | 409 | 同键不同业务请求 | null |
| EMAIL_TASK_STATE_CONFLICT | 409 | 邮件任务不是可重发状态 | null |
| FILE_TOO_LARGE | 413 | 文件或请求过大 | null |
| UNSUPPORTED_FILE_TYPE | 415 | 不支持的图片格式 | null |
| UNSUPPORTED_MEDIA_TYPE | 415 | 不支持的请求 Content-Type | null |
| PAYMENT_FAILED | 422 | 服务端明确模拟支付失败 | null |
| TOO_MANY_REQUESTS | 429 | 频率超限 | null |
| INTERNAL_ERROR | 500 | 未预期异常 | null |
| AUTH_SERVICE_UNAVAILABLE | 503 | 认证依赖故障 | null |
| STORAGE_UNAVAILABLE | 503 | OSS 暂不可用 | null |
| SERVICE_UNAVAILABLE | 503 | 必要服务暂不可用 | null |

## 十二、API 与数据库、页面的映射

| 模块 | 主要数据表 | 主要页面 / 功能 |
| --- | --- | --- |
| User | users | 注册、登录、个人中心、客户管理 |
| Catalog | games、taxonomy_terms、game_terms、game_media、promotions | 首页、浏览、详情、商品及分类、促销和媒体管理 |
| Trade | cart_items、orders、order_items、payments | 购物车、结算、支付结果、订单列表及详情、后台订单；批量个人状态只读聚合 |
| Library | game_entitlements、wishlist_items | 个人游戏库、愿望单 |
| Operation | activity_logs；只读订单及目录聚合 | 运营总览、销售报表、行为记录 |
| Notification | email_tasks | 邮件任务管理及后台发送 |

公共 API 不直接映射 Entity，Controller 接收明确 DTO，Service 校验并协调事务，Mapper 处理数据库访问，VO 描述响应；简单接口可复用模型，不强制每个接口都单独创建重复 DTO/VO。不改变 14 张表，不增加报价、库存、统计快照、令牌或文件策略表。

明确不提供：Refresh Token、Session、自动续期、动态 RBAC、公开管理员注册、库存及地址、真实支付回调、退款、客户端授权写入、任意订单状态修改、客户端购买日志上报、通用 OSS 上传删除、独立分类/标签两套 CRUD、Redis 管理 API、游戏安装包下载。

## 十三、接口测试与验收

S3 采用兼容 Spring Boot 4.2 的 Springdoc 3.x / OpenAPI 3 描述及 Swagger UI，使用 Apifox 进行调试，JUnit / Spring Boot Test 进行自动化验证。具体依赖版本在工程初始化时核对，生产 Swagger UI 默认关闭或限制访问。本文为设计契约，不代表 API 已实现。

| 编号 | 测试场景 | 预期结果 |
| --- | --- | --- |
| T01 | 合法注册及重复用户名/邮箱 | 首次 201，重复 409，密码哈希不泄露 |
| T02 | 注册提交 role=ADMIN 或 authVersion | 400，不能提升权限 |
| T03 | 超 BCrypt 字节长度、错误登录、超频 | 分别拒绝参数、统一 401、429 |
| T04 | 有效 JWT、过期、篡改、撤销及版本变更 | 正常访问或准确 401 |
| T05 | 玩家访问后台、跨账户订单/游戏库 | 403 或资源归属 404 |
| T06 | Redis 故障、撤销记录丢失 | 受保护 503；公开匿名降级；恢复前按规则轮换密钥 |
| T07 | 迟到的旧 JWT 401 响应 | 不清除新登录凭证 |
| T08 | 修改密码及禁用/启用玩家 | 旧 JWT 失效，重新启用不恢复旧令牌 |
| T09 | PATCH 字段省略与显式 null | 省略不修改，可空字段清除，非空字段 null 拒绝 |
| T10 | 分页边界、排序非法值、数组重复及分类类型错误 | 400；合法分页稳定排序 |
| T11 | 促销开始/结束边界及折扣筛选 | 使用正确有效价，公开商品只返回 ON_SALE |
| T12 | 分类 OR、标签 AND、组合筛选 | 返回正确集合 |
| T13 | 禁止修改归档商品、归档后历史游戏库 | 状态冲突；已购玩家仍能查看 |
| T14 | 分类项仍有关联、解除关联后删除 | 409；解除后成功 |
| T15 | 媒体归属错误、格式不符、文件超限及解码超限 | 404/415/413/400，不破坏已有引用 |
| T16 | OSS 上传成功但数据库失败、替换并发 | 不删除仍被引用对象；失败补偿或记录清理 |
| T17 | 截图排序提交重复/过期集合 | 拒绝；合法排序无唯一冲突 |
| T18 | 重复购物车/愿望单添加及已拥有商品 | 不重复；已拥有拒绝 |
| T19 | 逐款价格变化但总价不变 | 409 PRICE_CHANGED，不创建订单 |
| T20 | 相同下单键重放/不同内容复用键 | 原订单 200/409；无重复订单 |
| T21 | 创建订单响应丢失后重试 | 同键同内容返回原订单 |
| T22 | 支付时促销结束、有效期未过 | 使用订单快照价格 |
| T23 | 支付与超时取消、管理员下架并发 | 依锁顺序产生合法唯一结果 |
| T24 | 同订单重复支付、跨订单重复购买 | 原流水重放；重复权益冲突整笔回滚 |
| T25 | 一笔多游戏交易中任一核心步骤失败 | 无部分授权、支付、日志或邮件任务 |
| T26 | 支付响应丢失、查询后重试 | 识别原成功结果，不重复流水 |
| T27 | 零元领取 | FREE_CLAIM、零元流水及权益 |
| T28 | 个人状态批量查询、公开缓存命中 | 无个人数据泄露、无循环依赖 |
| T29 | 游客/登录玩家浏览及缓存命中 | 每个成功商城详情请求对应 VIEW 日志 |
| T30 | 统计跨日、零元订单、多分类 | 正确时区、销量口径及重复归类说明 |
| T31 | SMTP 失败与占用超时、旧 claim_token 更新 | 有限重试、旧执行者更新拒绝、交易不回滚 |
| T32 | FAILED 人工重发、并发重发与 SENT 重发 | 同任务新周期；不重复支付；非法状态拒绝 |
| T33 | 网关非 JSON 413/502、网络异常 | 前端稳健提示，不误注销、不误判支付失败 |
| T34 | 公开缓存失效失败、促销切换 | 短期最终一致；结算仍从 MySQL 读取权威价格 |

## 十四、审查修订记录与待验证事项

本版本纳入全部 21 项已确认修订：

| 编号 | 修订内容 | 落点 |
| --- | --- | --- |
| 01 | 游戏推荐合并商品修改 | API-19 / GameWrite |
| 02 | 媒体查询合并管理详情 | API-18 / AdminGameDetail |
| 03 | 删除独立促销详情、合并启停 | Catalog 促销三个接口 |
| 04 | 五个统计接口精简为三个 | Operation |
| 05 | 区分 requestId 与 Idempotency-Key | 2.2、8.2 |
| 06 | PATCH 缺失与 null | 2.4 |
| 07 | 分页、排序、数组及类型 | 2.3–2.4 |
| 08 | discountOnly、分类标签匹配 | Catalog 游戏列表 |
| 09 | 401、403、404、503 | 2.5–2.6、十一章 |
| 10 | 角色、归属、字段白名单 | 2.1、2.4、各接口 |
| 11 | 注册、密码、管理员账户保护 | User |
| 12 | 可选认证和敏感响应缓存 | 2.5、公开详情 |
| 13 | OSS 限制与归属 | 十章 |
| 14 | 逐款报价、价格变化及结算限制 | 8.1 |
| 15 | 幂等重放与网络重试 | 8.2、8.4 |
| 16 | 支付结果不明的恢复 | 8.4 |
| 17 | 支付、取消、超时规则 | 8.3 |
| 18 | 截图排序及分类项删除 | Catalog、十章 |
| 19 | 邮件重发与统计口径 | Operation、Notification、九章 |
| 20 | 批量状态归 Trade | 1.1、Trade |
| 21 | 首页热门只读聚合 | 1.1、Catalog |

**本轮补齐契约所作的细节决策**（未改变上游模型）：采用小写 ASCII 用户名和幂等键规范、注册不自动登录、个人资料仅开放昵称、API 默认 no-store、归档商品仅允许解除既有分类关联以便清理、上架必要简介和封面、报价及下单最多 50 款、批量状态最多 100 款、分页页码上限 10000、首页各区块数量、排序默认值、密码字节限制、图片解码限制、报表默认最近 7 日及 366 日上限、邮件重发及登录限流初值。上述参数为设计初值，需随 S1.4/S2/S3 与实际测试核对。

尚待验证：教师是否接受模拟支付、无库存数字交付及购买确认邮件；OSS、SMTP 服务商及配额、费用；限流阈值与 SMTP 收件频率控制；MySQL 排序规则与规范化比较一致性；浏览日志失败策略的实际可用性；并发锁顺序、死锁处理、Redis 故障恢复、接口联调和性能测试。本文件为静态设计，不声明已通过运行验证。

后续进入 S1.4 项目工程结构设计，依据六模块与 58 个接口契约确定前后端目录、Controller 分工、模型组织及公共基础设施。随后进行 S1.5 系统设计审查。未经确认不得扩大业务范围、变更认证方案或增加中间件。

### 参考基线

- `Arcadia-S1.1-总体架构设计-V1.3.md`：模块依赖、单 JWT、核心交易、Redis、OSS、部署。
- `Arcadia-S1.2-数据库设计-V1.3.md`：14 张业务表、实体约束、价格与事务、邮件任务、缓存及 OSS 设计。
- 本项目 S1.3 接口草案及用户确认的 21 项审查修订。
