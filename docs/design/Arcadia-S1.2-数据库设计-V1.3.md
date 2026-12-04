# S1.2 · Arcadia 数据库设计

> 文档版本：V1.3（审查修订版）  
> 所属阶段：S1 系统详细设计 · S1.2 数据库设计  
> 设计依据：S0 项目需求、S1.1 总体架构设计 V1.2、S1.2 V1.2 数据库方案及已确认的 17 项审查修订  
> 状态：设计基线，待实现与测试验证。本文不包含建表 SQL 或业务代码。

## 一、设计目标与范围

Arcadia 是面向玩家及商城运营人员的数字游戏商城。数据库设计需要支持用户认证、游戏浏览与搜索、分类及标签、定时促销、购物车、模拟支付、订单、数字游戏授权、愿望单、客户浏览及购买日志、销售统计、购买确认邮件等功能。

以 MySQL 为核心业务数据的唯一权威来源，Redis 管理 JWT 撤销记录、限流及可重建缓存，OSS 保存图片文件。后端保持 User、Catalog、Trade、Library、Operation、Notification 六个业务模块；不引入 Elasticsearch、Refresh Token、服务端 Session、本地文件持久化、实体库存、物流配送、真实支付及退款等模型。

### 1.1 本次修订记录

| 修订项 | V1.3 决策 |
| --- | --- |
| 分类与标签 | `categories`、`tags` 合并为 `taxonomy_terms` |
| 分类及标签关联 | `game_categories`、`game_tags` 合并为 `game_terms` |
| 核心实体 | 保留 `payments`、`game_entitlements`、`email_tasks` |
| 游戏状态 | 移除 `deleted`，增加 `ARCHIVED` 状态 |
| 首页推荐 | 移除 `is_featured`，使用可空 `featured_sort` |
| 金额 | 删除订单原价合计、优惠合计及明细优惠金额等可推导字段 |
| 支付时间 | 删除 `orders.paid_at`，由 `payments.paid_at` 保存支付时间 |
| 商品路由 | 默认以游戏 ID 定位详情，暂不保留 `slug`；S1.3/S2 如确认可读 URL 需求再补充 |
| 并发 | 支付事务锁定订单及相关商品，统一支付、取消、超时竞争规则 |
| 幂等 | 区分重复下单、重复支付、跨订单重复购买 |
| 价格 | 确认结算报价变化需重新确认，订单有效期内保留价格快照 |
| 促销 | 统一商品锁，检查时间重叠及跨表价格约束 |
| Redis 安全 | 区分安全状态与普通缓存，明确故障恢复 |
| 统计缓存 | 按需实现 |
| 邮件 | 增加任务占用标识，明确有限重试及占用超时恢复 |
| OSS | 新对象替换、提交后清理旧对象及失败补偿 |

原先 16 张 MySQL 业务表减少至 14 张，减少 12.5%，其余已确认业务范围保持不变。单 JWT 与仅 OSS 设计继承 S1.1 V1.2，并非本次新增架构选型。

### 1.2 设计原则

- **需求驱动**：每张表对应明确的业务数据，不为页面或技术名词单独建表。
- **规范化与快照**：以第三范式为基本原则；订单名称、成交价格、邮件内容等历史事实允许有明确目的的冗余。
- **一致性**：以 MySQL 本地事务、行锁、唯一约束和外键保护核心业务；Redis 与 OSS 不参与数据库事务。
- **边界清晰**：各业务模块负责自己的写入；跨模块通过 Service 协作，运营统计可使用专用只读 Mapper。
- **可验证**：所有字段、状态及约束均能对应具体业务场景与测试用例。

## 二、数据库总体规范

| 设计项 | 约定 |
| --- | --- |
| 数据库名称 | `arcadia` |
| 数据库 | MySQL 8，初始化时核对具体版本及 CHECK 约束支持（8.0.16 及以上） |
| 存储引擎 | InnoDB |
| 字符集 | utf8mb4 |
| 表与列名 | 小写 snake_case |
| 主键 | BIGINT 自增；`game_terms` 使用联合主键 |
| 金额 | DECIMAL(12,2)，CNY，使用十进制定点运算，不使用浮点数 |
| 时间 | DATETIME，应用与数据库连接统一 UTC；前端转换显示，报表明确统计时区 |
| 日期 | DATE，用于游戏发行日期 |
| 状态及类型 | TINYINT，使用固定枚举，不依赖 Java 枚举自然顺序 |
| 空值 | 未注明可空的字段均非空；可空时间表示对应事件尚未发生 |
| 外键 | 关联 ID 类型一致；默认限制性删除，不级联删除历史订单及权益 |
| 数据访问 | MyBatis-Plus，关联表、聚合查询及锁定查询按需要使用自定义 Mapper |
| 更新事务 | Spring Transaction；跨模块业务写入加入同一事务 |

用户名、邮箱在注册及查询前采用一致的规范化规则，唯一性与选定排序规则保持一致。OSS Key、订单号、幂等标识、任务占用标识使用符合其标识语义的精确比较，避免大小写不敏感排序规则造成误判。BIGINT ID 在面向 JavaScript 的接口中采用字符串表示，避免大整数精度丢失；具体响应类型在 S1.3 确定。

## 三、数据表规划与模块所有权

| 编号 | 所属模块 | 表名 | 中文名称 |
| --- | --- | --- | --- |
| 01 | User | `users` | 用户表 |
| 02 | Catalog | `games` | 游戏商品表 |
| 03 | Catalog | `taxonomy_terms` | 分类及标签表 |
| 04 | Catalog | `game_terms` | 游戏分类项关联表 |
| 05 | Catalog | `game_media` | 游戏媒体资源表 |
| 06 | Catalog | `promotions` | 促销表 |
| 07 | Trade | `cart_items` | 购物车条目表 |
| 08 | Trade | `orders` | 订单表 |
| 09 | Trade | `order_items` | 订单明细表 |
| 10 | Trade | `payments` | 支付记录表 |
| 11 | Library | `game_entitlements` | 游戏权益表 |
| 12 | Library | `wishlist_items` | 愿望单表 |
| 13 | Operation | `activity_logs` | 行为日志表 |
| 14 | Notification | `email_tasks` | 邮件任务表 |

管理员业务归属各自业务模块，不另建重复的 Admin 业务表。用户及管理员共享用户表，通过角色区分。购物车与愿望单虽然字段相似，但业务归属及生命周期不同，保持独立。支付记录与权益记录分别表达实际交易事件与拥有关系，不从订单中简单合并或删除。

## 四、实体关系设计

### 4.1 全局 ER 图

```mermaid
erDiagram
    USERS ||--o{ CART_ITEMS : adds
    USERS ||--o{ ORDERS : places
    USERS ||--o{ GAME_ENTITLEMENTS : owns
    USERS ||--o{ WISHLIST_ITEMS : collects
    USERS o|--o{ ACTIVITY_LOGS : generates
    GAMES ||--o{ GAME_TERMS : contains
    TAXONOMY_TERMS ||--o{ GAME_TERMS : classifies
    GAMES ||--o{ GAME_MEDIA : contains
    GAMES ||--o{ PROMOTIONS : offers
    GAMES ||--o{ CART_ITEMS : selected
    GAMES ||--o{ ORDER_ITEMS : purchased
    GAMES ||--o{ GAME_ENTITLEMENTS : authorized
    GAMES ||--o{ WISHLIST_ITEMS : collected
    GAMES ||--o{ ACTIVITY_LOGS : records
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--o| PAYMENTS : pays
    ORDERS ||--o{ EMAIL_TASKS : triggers
    ORDER_ITEMS ||--o| GAME_ENTITLEMENTS : grants
    ORDER_ITEMS o|--o| ACTIVITY_LOGS : purchase
```

图中实体名采用大写表示，实际表名为小写。订单至少包含一条明细由创建订单事务保证，而非仅依靠外键；已完成订单必须恰有一条成功支付记录且每条明细恰有一份权益。行为日志中的游客浏览可以不关联用户；浏览日志不关联订单明细，购买日志必须关联对应明细。

### 4.2 游戏目录关系

```mermaid
erDiagram
    GAMES ||--o{ GAME_TERMS : contains
    TAXONOMY_TERMS ||--o{ GAME_TERMS : classifies
    GAMES ||--o{ GAME_MEDIA : contains
    GAMES ||--o{ PROMOTIONS : offers
```

分类（CATEGORY）描述游戏所属类型，标签（TAG）描述游戏特征。两者共用分类项及关联表，查询、维护、统计时按类型区分。一款游戏可关联多个分类和标签。

### 4.3 关键交易实体关系

```mermaid
erDiagram
    USERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_ITEMS : contains
    GAMES ||--o{ ORDER_ITEMS : purchased
    ORDERS ||--o| PAYMENTS : paid
    ORDER_ITEMS ||--o| GAME_ENTITLEMENTS : grants
    USERS ||--o{ GAME_ENTITLEMENTS : owns
    GAMES ||--o{ GAME_ENTITLEMENTS : authorized
    ORDERS ||--o{ EMAIL_TASKS : triggers
```

订单记录历史交易，支付记录保存成功流水，游戏权益记录当前拥有关系。三者在成功交易事务中同步生成，不可分别独立提交。

## 五、详细数据字典

以下表格定义逻辑字段、类型、可空性与默认值。PK 表示主键，FK 表示外键，UK 表示唯一约束。默认值为业务设计约定，具体 DDL 在工程实现阶段确定。除显式列出的默认值外，由服务端在创建记录时提供值。

### 5.1 User · 用户中心

#### 表 01：users

管理普通玩家和管理员身份、资料及认证状态。

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 用户 ID |
| username | VARCHAR(50) | 否 | UK | 登录用户名 |
| email | VARCHAR(254) | 否 | UK | 注册邮箱 |
| password_hash | VARCHAR(255) | 否 | | BCrypt 密码哈希 |
| nickname | VARCHAR(50) | 否 | | 用户昵称 |
| avatar_key | VARCHAR(500) | 是 | NULL | OSS 头像对象 Key |
| role | TINYINT | 否 | 0 | 用户角色 |
| status | TINYINT | 否 | 1 | 账户状态 |
| auth_version | INT | 否 | 1 | 认证版本，正整数 |
| last_login_at | DATETIME | 是 | NULL | 最近一次成功登录时间 |
| created_at | DATETIME | 否 | 创建时间 | 注册时间 |
| updated_at | DATETIME | 否 | 更新时维护 | 更新时间 |

- role：0 = PLAYER，1 = ADMIN；公开注册只能创建 PLAYER。
- status：0 = DISABLED，1 = ACTIVE。禁用、角色变更、密码修改与认证版本递增应在同一账户更新事务中完成；登录及受保护请求校验当前账户状态与版本。密码校验和版本读取需对应同一账户状态，不得把旧密码验证结果与新版本拼接签发。
- `username`、`email` 各自唯一。密码哈希不出现在普通响应、日志或报表中。
- 不保存 JWT 原文、Refresh Token 或 Session。不为游客创建用户记录。
- 账户删除不在当前功能范围；对已有历史业务的用户使用禁用，不物理删除。

### 5.2 Catalog · 游戏目录

#### 表 02：games

游戏商品的基本信息及生命周期。

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 游戏 ID |
| name | VARCHAR(200) | 否 | | 游戏名称 |
| short_description | VARCHAR(500) | 是 | NULL | 简介 |
| description | TEXT | 是 | NULL | 详细介绍 |
| developer | VARCHAR(150) | 是 | NULL | 开发商 |
| publisher | VARCHAR(150) | 是 | NULL | 发行商 |
| release_date | DATE | 是 | NULL | 发行日期 |
| original_price | DECIMAL(12,2) | 否 | 非负 | 商品原价 |
| platforms | VARCHAR(200) | 是 | NULL | 支持平台的展示信息 |
| languages | VARCHAR(500) | 是 | NULL | 支持语言的展示信息 |
| minimum_requirements | TEXT | 是 | NULL | 最低配置要求 |
| recommended_requirements | TEXT | 是 | NULL | 推荐配置要求 |
| featured_sort | INT | 是 | NULL，非空时为正整数 | 首页推荐排序 |
| status | TINYINT | 否 | 0 | 商品状态 |
| created_at | DATETIME | 否 | 创建时间 | 创建时间 |
| updated_at | DATETIME | 否 | 更新时维护 | 更新时间 |

商品状态：

| 值 | 枚举 | 商城展示 | 可购买 |
| --- | --- | --- | --- |
| 0 | DRAFT | 否 | 否 |
| 1 | ON_SALE | 是 | 是 |
| 2 | OFF_SALE | 否 | 否 |
| 3 | ARCHIVED | 否 | 否 |

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> ON_SALE: 上架
    DRAFT --> ARCHIVED: 归档
    ON_SALE --> OFF_SALE: 下架
    OFF_SALE --> ON_SALE: 再上架
    OFF_SALE --> ARCHIVED: 归档
```

- 删除操作以归档实现；已上架商品先下架后归档。历史订单及已拥有游戏仍可查询下架、归档商品。当前不设计归档恢复流程。
- 取消 `deleted` 及 `is_featured`，不使用全局逻辑删除过滤隐藏历史商品。
- 仅已上架且 `featured_sort` 非空的游戏参与首页推荐；按排序值升序、ID 升序稳定展示。不要求推荐位置全局唯一。
- 原价可以为零，支持免费游戏领取；不保存库存、销量或永久促销价字段。
- 游戏详情默认按 ID 查询；不保留 `slug`（如 S1.3/S2 确有可读 URL 需求，再按设计变更补充）。平台与语言目前仅作展示，不建立额外字典表；若未来增加对应筛选，再重新评估模型。

#### 表 03：taxonomy_terms

统一保存游戏分类和标签。

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 分类项 ID |
| name | VARCHAR(50) | 否 | 与 type 组成 UK | 分类项名称 |
| type | TINYINT | 否 | 合法枚举 | 分类项类型 |
| sort_order | INT | 否 | 0，非负 | 展示顺序 |
| created_at | DATETIME | 否 | 创建时间 | 创建时间 |

- type：0 = CATEGORY（如动作、角色扮演），1 = TAG（如开放世界、魂类）。
- UK(type, name)，同一类型内名称唯一。分类项类型创建后不直接变更，避免将已关联的分类意外转换为标签；需要调整时创建目标类型条目并迁移关联。
- 分类报表只统计 CATEGORY；游戏筛选与管理接口需明确类型。

#### 表 04：game_terms

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| game_id | BIGINT | 否 | 联合 PK，FK games.id | 游戏 ID |
| term_id | BIGINT | 否 | 联合 PK，FK taxonomy_terms.id | 分类项 ID |

联合主键 (game_id, term_id)；反向索引 (term_id, game_id) 支持按分类项查询游戏。关联表不存在独立业务 ID；使用明确的联合条件进行新增、查询和删除，不依赖单主键 CRUD 方法。删除分类项前，在同一事务中清理其关联或拒绝删除，不影响游戏或历史订单。

#### 表 05：game_media

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 媒体 ID |
| game_id | BIGINT | 否 | FK games.id | 所属游戏 |
| media_type | TINYINT | 否 | 合法枚举 | 媒体类型 |
| object_key | VARCHAR(500) | 否 | UK | OSS 对象 Key |
| sort_order | INT | 否 | 0，非负 | 展示顺序 |
| created_at | DATETIME | 否 | 创建时间 | 上传登记时间 |

media_type：0 = COVER，1 = HERO，2 = SCREENSHOT。COVER 与 HERO 的排序值固定为 0；每个类型最多一张主图，截图可有多张。UK(game_id, media_type, sort_order) 保证位置唯一。上架前应具备必要展示信息及封面；截图和宣传图数量按页面需求确定。

不设置 `storage_type`，不存储图片二进制、临时签名 URL 或 OSS 凭证。OSS 访问地址根据对象 Key 和环境配置生成。

#### 表 06：promotions

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 促销 ID |
| game_id | BIGINT | 否 | FK games.id | 对应游戏 |
| name | VARCHAR(100) | 否 | | 促销名称 |
| sale_price | DECIMAL(12,2) | 否 | 非负 | 促销价格 |
| start_at | DATETIME | 否 | | 开始时间 |
| end_at | DATETIME | 否 | 晚于 start_at | 结束时间 |
| enabled | TINYINT | 否 | 1 | 是否启用（0 否，1 是） |
| created_at | DATETIME | 否 | 创建时间 | 创建时间 |
| updated_at | DATETIME | 否 | 更新时维护 | 更新时间 |

促销有效区间采用左闭右开 [start_at, end_at)。有效促销必须启用、当前时间在活动区间内，且游戏在售。无有效促销时使用原价。折扣额和折扣比例动态计算；原价为零时不计算除法折扣率。

同一游戏的已启用促销区间不得重叠，允许前一个活动结束时立即开始下一个活动。新增、修改、启用促销和修改原价均先锁定所属游戏，再读取最新促销记录并校验；当前及未来仍生效的已启用促销价不得超过原价，历史活动不追溯改写。创建订单读取价格遵守同一商品锁定约定（见第七章）。

### 5.3 Trade · 交易中心

#### 表 07：cart_items

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 条目 ID |
| user_id | BIGINT | 否 | FK users.id | 玩家 ID |
| game_id | BIGINT | 否 | FK games.id | 待购游戏 ID |
| created_at | DATETIME | 否 | 创建时间 | 添加时间 |

UK(user_id, game_id)。无需购物车主表、数量、价格快照。添加时验证游戏在售且未拥有；结算时重新校验。对已下架或已拥有的条目展示不可购买状态并允许删除。支付成功后删除已购条目，不清空整辆购物车。

#### 表 08：orders

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 内部订单 ID |
| order_no | VARCHAR(40) | 否 | UK | 对外订单号 |
| user_id | BIGINT | 否 | FK users.id | 购买玩家 |
| request_id | VARCHAR(64) | 否 | 与 user_id 组成 UK | 下单幂等标识 |
| total_amount | DECIMAL(12,2) | 否 | 非负 | 订单应付金额 |
| status | TINYINT | 否 | 0 | 订单状态 |
| created_at | DATETIME | 否 | 创建时间 | 下单时间 |
| expires_at | DATETIME | 否 | 晚于 created_at | 支付截止时间，暂定 30 分钟 |
| completed_at | DATETIME | 是 | NULL | 支付及授权完成时间 |
| cancelled_at | DATETIME | 是 | NULL | 取消时间 |

UK(order_no)、UK(user_id, request_id)。订单状态：0 = PENDING，1 = COMPLETED，2 = CANCELLED。完成时 `completed_at` 非空且 `cancelled_at` 为空；取消时反之；待支付两者均为空。完成、取消为终态，不重新打开历史订单。

原价合计、优惠合计从订单明细计算，不保存 `original_amount`、`discount_amount`；不保存 `paid_at`，支付时间见支付表。保留 `total_amount` 用于金额校验、列表及统计，必须与明细成交金额合计一致。

#### 表 09：order_items

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 订单明细 ID |
| order_id | BIGINT | 否 | FK orders.id | 所属订单 |
| game_id | BIGINT | 否 | FK games.id | 所购买游戏 |
| game_name | VARCHAR(200) | 否 | 名称快照 | 下单时游戏名称 |
| original_price | DECIMAL(12,2) | 否 | 非负 | 下单时原价 |
| final_price | DECIMAL(12,2) | 否 | 0 至 original_price | 下单时成交价 |

UK(order_id, game_id)。不保存数量（每份权益对应一款游戏），不保存 `discount_amount`。订单创建后明细及价格快照不可修改。游戏改名、改价、下架或归档不改变已创建订单的快照。有效期内是否可支付仍需核实当前游戏状态。

金额规则：明细优惠额 = original_price − final_price；订单原价合计 = 各明细原价之和；订单应付金额 = 各明细成交价之和；订单优惠额 = 原价合计 − 应付金额。金额合计不得超过字段范围。跨表合计关系由交易事务保证。

#### 表 10：payments

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 支付记录 ID |
| payment_no | VARCHAR(40) | 否 | UK | 支付流水号 |
| order_id | BIGINT | 否 | FK orders.id，UK | 对应订单 |
| payment_method | TINYINT | 否 | 合法枚举 | 付款方式 |
| amount | DECIMAL(12,2) | 否 | 非负 | 模拟成功支付金额 |
| paid_at | DATETIME | 否 | 交易业务时间 | 支付时间 |

payment_method：0 = MOCK_PAYMENT，1 = FREE_CLAIM。零元订单使用 FREE_CLAIM；其他使用 MOCK_PAYMENT。支付金额必须等于订单应付金额。只保存成功支付流水；模拟失败不插入支付记录。每个订单最多一笔成功支付，已完成订单必须存在一笔对应记录。模拟支付与授权在同一事务中完成，支付及完成时间可使用同一个业务时间。

### 5.4 Library · 游戏收藏

#### 表 11：game_entitlements

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 游戏权益 ID |
| user_id | BIGINT | 否 | FK users.id | 权益拥有者 |
| game_id | BIGINT | 否 | FK games.id | 游戏 ID |
| order_item_id | BIGINT | 否 | FK order_items.id，UK | 权益来源明细 |
| acquired_at | DATETIME | 否 | 交易业务时间 | 获得时间 |

UK(user_id, game_id)、UK(order_item_id)。这两项约束分别防止跨订单重复购买和单个明细重复授权。权益记录由 Trade 协调、Library 服务在交易事务中创建；不提供任意发放或删除权益接口。`user_id` 必须等于明细所属订单的购买者，`game_id` 必须等于明细游戏 ID。独立外键不能保证这些跨表一致性，需要业务事务保护。

个人游戏库直接查询权益及对应游戏信息，不建立 `libraries` 主表。权益为课程系统内模拟数字授权，不是实际商业游戏许可证。

#### 表 12：wishlist_items

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 收藏条目 ID |
| user_id | BIGINT | 否 | FK users.id | 玩家 ID |
| game_id | BIGINT | 否 | FK games.id | 收藏游戏 ID |
| created_at | DATETIME | 否 | 创建时间 | 收藏时间 |

UK(user_id, game_id)。不保存价格或折扣快照。已购游戏不允许新增收藏；购买完成后清理对应条目。可将收藏游戏加入购物车，但不因此锁定价格。已下架商品显示不可购买状态。

### 5.5 Operation · 运营管理

#### 表 13：activity_logs

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 日志 ID |
| user_id | BIGINT | 是 | FK users.id，NULL | 游客浏览时可空 |
| game_id | BIGINT | 否 | FK games.id | 被浏览或购买的游戏 |
| action_type | TINYINT | 否 | 合法枚举 | 行为类型 |
| order_item_id | BIGINT | 是 | FK order_items.id，NULL | 购买来源明细 |
| created_at | DATETIME | 否 | 行为时间 | 记录时间 |

- action_type：0 = VIEW，1 = PURCHASE。
- VIEW 必须不关联订单明细，允许 user_id 为空；PURCHASE 必须同时关联用户、游戏和订单明细，归属与已完成订单一致。
- UK(action_type, order_item_id) 防止购买明细重复生成日志；MySQL 唯一索引允许多个 NULL，普通浏览可以重复记录。
- 浏览行为由服务端在实际成功展示详情的业务请求中记录，避免仅依靠客户端上报；缓存命中也不能遗漏正常浏览记录。购买日志在交易事务内生成。
- 不记录密码、JWT、OSS 密钥或无业务必要的敏感信息。客户行为查询仅向授权管理员开放。

### 5.6 Notification · 通知中心

#### 表 14：email_tasks

| 字段 | 类型 | 可空 | 默认/约束 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 否 | PK，自增 | 任务 ID |
| order_id | BIGINT | 否 | FK orders.id | 对应订单 |
| email_type | TINYINT | 否 | 0 | 购买及数字交付确认 |
| recipient | VARCHAR(254) | 否 | 邮箱快照 | 收件地址 |
| payload | JSON | 否 | 内容快照 | 订单号、游戏名称列表、成交金额及购买时间 |
| status | TINYINT | 否 | 0 | 发送状态 |
| retry_count | INT | 否 | 0，非负 | 已领取的重试次数，不含首次领取 |
| next_retry_at | DATETIME | 是 | 初次可执行时间 | 待执行任务的下次领取时间 |
| lease_until | DATETIME | 是 | NULL | 占用截止时间 |
| claim_token | VARCHAR(64) | 是 | NULL | 本次领取唯一标识 |
| last_error | VARCHAR(1000) | 是 | NULL | 最近失败原因，需脱敏 |
| sent_at | DATETIME | 是 | NULL | SMTP 接受发送时间 |
| created_at | DATETIME | 否 | 创建时间 | 创建时间 |
| updated_at | DATETIME | 否 | 更新时维护 | 更新时间 |

UK(order_id, email_type)。email_type 暂仅 0 = PURCHASE_CONFIRMATION。status：0 = PENDING，1 = SENDING，2 = SENT，3 = FAILED（自动重试耗尽或不可重试错误）。SENT 代表 SMTP 服务接受发送，不保证邮件已进入收件箱或被阅读。

首次任务在交易事务内登记，邮件 payload 保存生成邮件所需的快照，使 Notification 不必反向调用 Trade 的支付服务。发送及重试规则见第九章。

## 六、完整性约束与索引

### 6.1 完整性约束

数据完整性由数据库、事务和业务校验共同保证，不能仅依靠前端校验。

| 表名 | 必要的唯一约束（主键除外） | 主要单行约束 |
| --- | --- | --- |
| users | username；email | 合法 role/status；auth_version > 0 |
| games | 无 | original_price ≥ 0；合法 status；featured_sort 为空或正整数 |
| taxonomy_terms | (type, name) | 合法 type；sort_order ≥ 0 |
| game_terms | 联合主键已保证唯一 | 两个外键均非空 |
| game_media | object_key；(game_id, media_type, sort_order) | 合法 media_type；sort_order ≥ 0；主图排序固定为 0 |
| promotions | 无 | sale_price ≥ 0；start_at < end_at；enabled 为 0 或 1 |
| cart_items | (user_id, game_id) | 两个外键均非空 |
| orders | order_no；(user_id, request_id) | 金额非负；合法状态；截止时间晚于创建时间；状态与完成、取消时间匹配 |
| order_items | (order_id, game_id) | 0 ≤ final_price ≤ original_price |
| payments | payment_no；order_id | 金额非负；合法支付方式；零元领取对应零金额 |
| game_entitlements | (user_id, game_id)；order_item_id | 三个关联 ID 均非空 |
| wishlist_items | (user_id, game_id) | 两个外键均非空 |
| activity_logs | (action_type, order_item_id) | 浏览不关联明细；购买必须关联用户及明细 |
| email_tasks | (order_id, email_type) | 合法状态及类型；重试次数非负；占用字段及发送时间与状态匹配 |

跨表约束不能通过普通 CHECK 表达，必须通过统一业务入口及事务维护：

- 订单至少包含一条明细，订单总金额等于明细成交价之和。
- 成功支付金额等于订单总金额；已完成订单恰有一笔成功支付记录；待支付或已取消订单不存在成功支付记录、权益或购买确认任务。
- 每条成功订单明细恰有一份权益及一条购买日志。权益、购买日志中的 user_id 和 game_id 必须匹配原始订单及明细。
- 促销不重叠，且当前及未来生效的促销价不高于原价。相关写入必须使用同一商品锁。
- 商品下架、归档不能破坏已有交易与授权关系；购买授权不能由独立的任意写入接口绕过。
- 订单创建后金额及明细不可修改，终态不可逆转；外键不足以保证全部状态流转规则。

### 6.2 外键及删除策略

以下关联均设计为数据库外键，主键及关联列类型保持一致。默认使用限制性删除规则，业务关联清理由对应服务显式执行。

| 子表 | 外键列 → 父表 | 删除策略 |
| --- | --- | --- |
| game_terms | game_id → games.id；term_id → taxonomy_terms.id | 先清理关联再删除分类项；不级联删除游戏 |
| game_media | game_id → games.id | 删除媒体记录后清理 OSS 对象；归档游戏保留展示资源 |
| promotions | game_id → games.id | 不级联删除；已结束活动保留历史 |
| cart_items | user_id → users.id；game_id → games.id | 条目可显式删除 |
| orders | user_id → users.id | 保留用户与交易关系 |
| order_items | order_id → orders.id；game_id → games.id | 禁止破坏历史明细 |
| payments | order_id → orders.id | 保留成功支付记录 |
| game_entitlements | user_id → users.id；game_id → games.id；order_item_id → order_items.id | 禁止破坏数字权益及来源关系 |
| wishlist_items | user_id → users.id；game_id → games.id | 条目可显式删除 |
| activity_logs | user_id → users.id；game_id → games.id；order_item_id → order_items.id | 保留日志关系，游客 user_id 可空，浏览 order_item_id 可空 |
| email_tasks | order_id → orders.id | 保留发送状态及通知记录 |

当前版本不提供历史订单、支付流水或权益的物理删除功能。用户通过账户禁用处理，游戏通过 ARCHIVED 处理。分类报表按当前分类关系计算，分类调整可能改变历史订单的分类归属；当前不提供历史分类快照报表。

### 6.3 主要查询索引

主键与第 6.1 节列出的唯一约束均建立对应索引，不重复创建相同前缀且无独立用途的索引。以下是额外的建议索引；具体索引名及执行计划在实现阶段验证。

| 表 | 建议索引列（按顺序） | 对应查询 |
| --- | --- | --- |
| users | (created_at, id) | 客户列表、注册时间统计 |
| games | (status, release_date, id) | 在售新品、分页 |
| games | (status, featured_sort, id) | 首页推荐 |
| taxonomy_terms | (type, sort_order, id) | 分类、标签列表 |
| game_terms | (term_id, game_id) | 反向分类筛选及分类统计 |
| promotions | (game_id, enabled, start_at) | 有效促销及区间冲突检查 |
| cart_items | (user_id, created_at, id) | 购物车按添加时间排序 |
| orders | (user_id, created_at, id) | 用户历史订单 |
| orders | (status, expires_at, id) | 超时订单扫描 |
| orders | (status, completed_at, id) | 成交订单与销售趋势 |
| orders | (created_at, id) | 后台订单列表 |
| order_items | (game_id, order_id) | 商品销量统计 |
| game_entitlements | (user_id, acquired_at, id) | 个人游戏库排序 |
| wishlist_items | (user_id, created_at, id) | 愿望单排序 |
| activity_logs | (user_id, created_at, id) | 用户行为历史 |
| activity_logs | (game_id, action_type, created_at) | 游戏浏览热度、行为统计 |
| email_tasks | (status, next_retry_at, id) | 到期任务领取 |
| email_tasks | (status, lease_until, id) | 超时任务恢复 |

检查每个外键是否已有以该列为首列的索引；缺失的必要外键索引在建表时补齐。例如购物车和愿望单的 game_id、行为日志的 order_item_id 等。媒体资源的唯一位置索引已经覆盖按游戏及类型读取图片的场景，无需再重复创建同结构索引。

游戏名称搜索初期使用 MySQL 条件查询与分页；任意位置模糊搜索通常无法有效使用普通 B+ 树索引，不为此提前引入 Elasticsearch。索引是否保留应结合真实查询、数据量及 EXPLAIN 验证，而非一律强制建立所有建议索引。

## 七、交易规则、事务及并发控制

### 7.1 价格与订单有效期

| 阶段 | 数据来源与价格规则 |
| --- | --- |
| 浏览游戏 | 允许短期缓存的公共价格；展示当前可用优惠 |
| 加入购物车 | 保存商品关系，不锁定价格 |
| 结算确认 | 服务端读取 MySQL，验证商品及报价；与玩家确认的报价不一致则返回新报价并要求重新确认 |
| 创建订单 | 保存各游戏名称、原价、成交价与总金额快照，暂定有效期 30 分钟 |
| 模拟支付 | 使用有效订单快照，不按支付时现价重新计价；仍校验商品是否在售及玩家是否已拥有 |
| 订单超时 | 不再接受支付，取消订单后重新结算 |

服务端计算是权威依据，客户端提交的确认报价只用于识别价格变化，不能替代服务端计算。报价比较至少覆盖游戏 ID 集合及每款游戏确认成交价，不能仅比较总金额。获取相关商品锁后，以同一业务时间点读取最新商品及有效促销；所有相关价格管理操作遵守同一锁规则。若发现价格变化，不创建未经玩家确认的订单。

例如原价 298 元、促销价 198 元的游戏在 11:58 创建订单、12:00 结束促销：只要商品仍在售且 30 分钟有效期内满足购买条件，支付仍按 198 元快照处理。12:02 首次创建订单则按届时有效价格重新确认。

### 7.2 创建订单事务

1. 识别当前玩家，检查下单幂等标识及请求内容；若已有相同请求对应订单，返回原订单。相同标识与不同游戏集合或影响下单内容的参数不匹配时，拒绝请求。
2. 校验非空且不重复的待购游戏集合，按游戏 ID 升序锁定相关商品记录；使用当前读检查在售状态、促销和已有权益。
3. 计算各游戏成交价格及订单应付金额，比较玩家确认的报价，必要时要求重新确认。
4. 同一事务内创建 PENDING 订单和全部订单明细；保存创建时间、截止时间和历史价格快照。
5. 提交事务后返回订单。创建订单不发放权益，不产生成功支付，不提前清除购物车。

并发请求触发 (user_id, request_id) 唯一冲突时，回滚失败事务后查询已有结果，再比较请求内容，不能在已经回滚的事务中继续创建订单。当前业务可通过已保存明细比较规范化游戏集合和确认成交价；S1.3 若增加其他影响订单内容的参数，需要补充等效的幂等比较依据。

### 7.3 支付及数字授权事务

```mermaid
flowchart TD
    A[发起模拟支付] --> B[开启事务并锁定订单]
    B --> C{归属和状态合法?}
    C -->|已完成且归属合法| D[返回已有成功结果]
    C -->|无权限或已取消| E[拒绝请求]
    C -->|待支付| F[按游戏 ID 升序锁定商品]
    F --> G{仍在有效期且商品可购买?}
    G -->|否| H[拒绝支付或提交超时取消]
    G -->|是| I{模拟支付结果成功?}
    I -->|否| J[保持待支付]
    I -->|是| K[登记成功支付流水]
    K --> L[发放全部游戏权益]
    L --> M[登记购买日志并清理已购条目]
    M --> N[订单更新为已完成]
    N --> O[登记购买确认邮件任务]
    O --> P{事务提交成功?}
    P -->|否| Q[回滚交易并返回失败]
    P -->|是| R[购买成功与游戏库到账]
    P -->|是| S[后台异步发送邮件]
```

核心事务规则：

- 支付首先锁定订单并核对归属、状态。已经完成的同一订单返回原支付结果，不重复执行授权。
- 按游戏 ID 升序锁定所有关联游戏，锁定后重新验证商品状态、已有权益；等待商品锁后再次判断订单期限。时间有效条件为当前时间严格早于 expires_at。
- 以锁定后的权威数据及价格快照完成模拟支付。不接受客户端提供的成功流水、任意付款金额或授权结果。
- 模拟支付成功流水、游戏权益、购买日志、购物车及愿望单清理、订单完成、邮件任务属于同一个 MySQL 本地事务。各模块服务加入该事务，不独立提交。
- 任一核心步骤失败时全部回滚；禁止吞掉唯一约束冲突、死锁或数据库异常后继续提交部分结果。死锁等可重试错误仅在整笔事务回滚后有限重试或提示用户重试，并复用幂等标识。
- 邮件 SMTP 网络调用不进入交易事务，交易提交后由后台任务执行。Redis 缓存失效及 OSS 操作也不得被当作事务内的数据库写入。

### 7.4 订单状态与取消竞争

```mermaid
stateDiagram-v2
    [*] --> PENDING: 创建订单
    PENDING --> COMPLETED: 模拟支付及授权成功
    PENDING --> CANCELLED: 主动取消或超时
    PENDING --> PENDING: 支付失败或事务回滚
    COMPLETED --> [*]
    CANCELLED --> [*]
```

支付、主动取消、定时超时取消均通过同一订单行锁或等效条件更新协调；只有 PENDING 可以发生状态变更。超时任务锁定订单后重新判断状态及时间，不覆盖已完成订单。超时取消应实际提交，不因后续抛出业务异常而撤销取消更新；也可先拒绝超时支付，再由独立的取消事务处理。已完成和已取消订单均不可重新支付或恢复待支付。

### 7.5 商品修改及跨订单并发

管理员修改原价、促销、上架、下架、归档均先锁定对应游戏行，再读取及修改相关数据。锁必须保持至事务提交；付款事务使用同样的锁规则。因此，下架和付款根据锁的取得顺序确定结果，不会在下架提交后仍基于旧状态发放新权益。

购物车和愿望单新增操作也在商品锁保护下校验在售及已有权益，避免支付清理完成后并发请求又写入已购条目。统一采用“订单（如涉及）→ 游戏（按 ID 升序）→ 关联业务记录”的锁定方向，禁止业务反向获取订单锁；涉及多条记录时采用稳定排序。实际实现使用锁定读或等效的当前读，避免事务早期普通快照读导致状态校验过期。以上是降低竞态与死锁风险的规则，仍需进行并发测试。

两个不同订单可能包含同一玩家的同一游戏。即使服务层校验失误，权益 UK(user_id, game_id) 仍是最终防线。一个订单成功后，另一个订单若包含已购游戏，则拒绝整个订单支付并回滚，不进行部分成交。玩家可以取消该待支付订单或等待其超时，再创建新订单。

### 7.6 幂等性分层

| 场景 | 防护机制 | 重复请求行为 |
| --- | --- | --- |
| 相同下单请求 | orders 的 UK(user_id, request_id) | 相同内容返回已有订单；不同内容拒绝 |
| 同一订单重复支付 | 订单状态、订单锁、payments 的 UK(order_id) | 已完成返回原成功流水，不重复扣款或授权 |
| 不同订单重复购买同一游戏 | 商品锁、拥有校验、权益 UK(user_id, game_id) | 仅一个成功，冲突订单不得部分提交 |
| 同一明细重复授权 | 权益 UK(order_item_id) | 拒绝重复授权写入 |
| 同一明细重复购买日志 | 日志 UK(action_type, order_item_id) | 不重复记录 |
| 同类通知任务重复登记 | 任务 UK(order_id, email_type) | 不产生第二条任务 |

## 八、Redis 数据设计

### 8.1 Key 规划

沿用总体架构 V1.2 单 JWT 方案；不存储 Session 或 Refresh Token。Redis 在初始化时引入，先实现认证与限流，再按业务模块实现缓存。

| Key 模式 | 数据类型 | 内容 | 初始过期策略 |
| --- | --- | --- | --- |
| `arcadia:auth:revoked:{jti}` | String | 撤销标记 | JWT 剩余有效期 + 允许的时钟偏差 |
| `arcadia:auth:login-limit:{key}` | String | 登录限流计数 | 15 分钟窗口 |
| `arcadia:cache:game:{id}` | String | 公共商品详情 JSON | 5 分钟，受促销边界限制 |
| `arcadia:cache:home` | String | 首页公共推荐、热门、新品等聚合数据 | 2 分钟，受促销边界限制 |
| `arcadia:cache:stats:{range}` | String | 对应统计范围及口径的公共运营结果 | 按需实现，初始 1 分钟 |

统计缓存若实现，Key 需包含所有影响结果的维度（日期范围、时区、筛选条件等），避免不同查询混用结果；不得混入个人数据或跳过管理端权限校验。限流 Key 应采用规范化身份标识及必要来源维度，使用原子计数及过期设置，不包含密码或完整 JWT。具体阈值由 S1.3 和安全测试确定。

### 8.2 单 JWT 撤销机制

```mermaid
sequenceDiagram
    participant B as 浏览器
    participant S as 认证服务
    participant R as Redis
    participant D as MySQL
    B->>S: 登录
    S->>D: 验证账户及密码哈希
    S-->>B: 签名 JWT（sub、jti、exp、auth_version 等）
    B->>S: 携带 Bearer JWT 请求
    S->>S: 校验签名、算法及声明
    S->>R: 检查 jti 撤销记录
    S->>D: 检查账户状态、角色及认证版本
    S-->>B: 认证通过或拒绝
    B->>S: 主动注销
    S->>R: 写入撤销标记及剩余 TTL
    R-->>S: 写入成功
    S-->>B: 注销成功，清除凭证
```

签发 JWT 暂定固定 1 小时有效期；前端使用 sessionStorage 保存令牌，不自动续期。服务端验证签发方、受众、签名、允许算法、过期时间及必要声明，再检查 jti 是否撤销和 MySQL 当前账户状态、角色及 auth_version。修改密码、禁用账户或角色变更递增认证版本，以使之前签发的凭证失效。JWT 已过期时重新登录，不需要刷新接口或刷新令牌表。

### 8.3 安全状态与缓存隔离及故障恢复

| 数据类别 | 权威性与失效处理 |
| --- | --- |
| JWT 撤销标记 | 安全状态，在令牌可接受期间不可意外丢失；不能当作普通缓存清除 |
| 登录限流计数 | 临时安全控制；丢失会降低限流效果，认证服务不应绕过限流策略 |
| 商品及统计缓存 | 可重建数据；丢失时允许直接查询 MySQL |

当前使用一个 Redis 实例，独立 Key 命名空间，禁止通过全库清理操作清除业务缓存。使用 noeviction 策略、持久化及容量监控，防止内存淘汰撤销标记；缓存写入失败时允许降级，撤销标记写入失败不能确认服务端注销成功。

受保护接口在 Redis 故障时不得跳过撤销检查，应返回服务暂不可用；公开查询可降级为匿名访问 MySQL。登录限流不可用时登录服务应拒绝或暂缓请求，不无条件放行。Redis 重启、恢复备份或数据清理后，如果不能确认撤销记录完整性，暂停受保护接口，在恢复认证前轮换 JWT 签名密钥使旧 JWT 全部失效，并确保所有验证入口不再接受旧密钥。持久化只能减少丢失风险，不能独立证明撤销记录完整。

### 8.4 缓存一致性

使用 Cache Aside：读取时优先 Redis，未命中或缓存不可用时查询 MySQL，尽可能回填缓存。商品、分类项、媒体、促销和推荐设置的修改在数据库提交成功后失效相关游戏及首页缓存；完成交易后按需失效热门榜单和统计缓存。

促销价格缓存 TTL 不超过配置 TTL 与下一次已知促销切换时间之间的较小值。首页包含多款游戏时考虑其中最早的价格切换时间。缓存已知即将失效的内容时不应延长旧价格的有效期。采用短 TTL 接受普通展示的有限最终一致性，不承诺缓存与 MySQL 始终严格同步；并发回填旧数据及缓存删除失败需纳入测试。

商品详情缓存不包含个人游戏拥有状态、购物车状态或愿望单状态。订单结算、商品可购买性、支付金额、权限及权益判断均读取权威数据。若图片 URL 为短期签名地址，缓存对象 Key 或确保 URL 有效期覆盖缓存使用时间，不将过期 URL 作为长期数据保存。

## 九、邮件任务可靠性设计

### 9.1 任务状态机

```mermaid
stateDiagram-v2
    [*] --> PENDING: 交易事务登记
    PENDING --> SENDING: 原子领取
    SENDING --> SENT: SMTP 接受
    SENDING --> PENDING: 可重试失败或占用超时
    SENDING --> FAILED: 重试耗尽或不可重试错误
    FAILED --> PENDING: 授权人工重发
    SENT --> [*]
```

| 状态 | 字段约定 |
| --- | --- |
| PENDING | next_retry_at 非空，lease_until 与 claim_token 为空，sent_at 为空 |
| SENDING | lease_until 与 claim_token 非空，next_retry_at 为空，sent_at 为空 |
| SENT | sent_at 非空，next_retry_at、lease_until、claim_token 为空 |
| FAILED | 保留 last_error；next_retry_at、lease_until、claim_token、sent_at 为空 |

### 9.2 领取与重试

- 后台定时任务查询到期 PENDING 记录，通过短事务原子领取并设置新的 claim_token 和 lease_until，提交领取事务后再调用 SMTP。
- 任何成功、失败状态更新都须匹配当前 SENDING 状态和本次 claim_token，旧执行者不得覆盖新执行者结果。
- 发送中任务占用超时后，由恢复任务进行条件更新；可重试时恢复 PENDING，不可重试或次数耗尽则置 FAILED。恢复任务与正常完成更新同样受并发条件保护。
- 暂定首次发送加最多 3 次自动重试；重试间隔依次为 1、5、15 分钟。首次领取不计入 retry_count，后续每次成功领取重试任务时原子增加 retry_count，而非等待 SMTP 返回后再增加。首次执行即崩溃的任务按超时恢复进入第一次重试；此后每次异常领取也消耗相应重试预算。
- 设置 SMTP 连接、读写超时及合理占用期限，避免任务长期阻塞。不可重试错误提前置 FAILED，保存脱敏后的 last_error。人工重发仅允许有权限的管理人员针对失败任务重新安排一个有限的重试周期，复用同一任务 ID，不创建重复记录；是否提供管理界面在 S1.3 确定。

占用标识能防止旧线程错误更新数据库，但不能阻止已发出的 SMTP 请求被外部服务接受。发送成功后、数据库状态更新前进程崩溃时，仍可能再次发送邮件。当前方案保证通知任务可追踪、有限重试，不承诺严格 exactly-once 投递。

## 十、OSS 文件数据设计

### 10.1 存储对象规划

开发和生产均使用 OSS，不提供本地持久化存储或存储策略切换。MySQL 仅记录 `game_media.object_key` 和 `users.avatar_key`。

示例对象 Key 层级（对象存储实际使用 Key 前缀，而非传统目录）：

```text
arcadia/
├── games/
│   └── {game_id}/
│       ├── cover/{unique_id}.webp
│       ├── hero/{unique_id}.webp
│       └── screenshots/{unique_id}.webp
└── avatars/
    └── {user_id}/{unique_id}.webp
```

扩展名按实际允许且校验后的文件格式生成，上述 WebP 仅为示例。对象 Key 由服务端生成，采用唯一文件名，不直接覆盖已引用对象；数据库内不保存 OSS 密钥或短期签名 URL。开发及生产采用独立 Bucket 或独立前缀与最小权限凭证。上传游戏媒体要求管理员权限，上传头像要求用户身份及归属校验，限制文件类型与大小。仅使用有权使用的图片素材。

### 10.2 图片上传与替换

```mermaid
flowchart TD
    A[校验上传权限、文件类型和大小] --> B[生成唯一对象 Key]
    B --> C[上传新对象至 OSS]
    C --> D{上传成功?}
    D -->|否| E[返回上传失败]
    D -->|是| F[事务内锁定业务记录并更新引用]
    F --> G{数据库提交成功?}
    G -->|否| H[尝试清理新对象]
    G -->|是| I[失效相关缓存]
    I --> J[确认旧对象无其他业务引用]
    J --> K[清理旧对象]
    K --> L[失败则记录日志，后续清理]
```

替换资源时，在数据库事务中锁定相应商品或用户记录，读取当前实际引用并更新，不使用事务外读取的旧 Key 直接覆盖并发操作结果。提交后清理被替换的实际旧对象。对象 Key 不重新分配给其他记录，清理前核实商品媒体和用户头像均不再引用该对象；考虑缓存及签名 URL 的短期访问有效期，必要时延迟旧对象清理。数据库提交结果不确定时，应先重新查询权威引用，再决定是否删除新对象。

| 异常情况 | 处理原则 |
| --- | --- |
| 上传失败 | 不登记媒体，不影响原有资源 |
| 上传成功、数据库写入确定失败 | 补偿删除新对象，失败记录待清理日志 |
| 数据库提交成功、旧对象删除失败 | 保留新引用，记录孤立对象清理事项 |
| OSS 暂时不可用 | 上传失败明确提示；图片展示降级为占位图，不切换本地存储 |
| 游戏下架或归档 | 保留历史交易及游戏库需要的图片 |
| 文件删除 | 先提交引用变更，再清理无引用对象 |

OSS 与 MySQL 之间没有共同事务。当前使用操作顺序、补偿及必要的人工清理即可，不引入分布式事务或独立文件任务表。生产环境应保留必要的清理记录及备份策略，具体供应商、Bucket、访问域名和费用在初始化及部署阶段确定。

## 十一、运营统计与数据访问边界

### 11.1 统计口径

| 指标 | 数据来源及口径 |
| --- | --- |
| 注册玩家数 | users 中 PLAYER 账户数；禁用账户仍属于历史注册账户 |
| 在售游戏数 | games.status = ON_SALE |
| 模拟成交额 | COMPLETED 订单的 total_amount 合计 |
| 成交订单数 | COMPLETED 订单数，包含零元领取 |
| 游戏销量 | COMPLETED 订单关联的 order_items 数量，包含零元领取 |
| 每日销售趋势 | 按 completed_at 与指定报表时区聚合 |
| 游戏销量排行榜 | 成功明细按 game_id 分组计数 |
| 游戏浏览热度 | activity_logs 中 VIEW 记录数 |
| 客户购买历史 | 当前用户关联的 orders 和 order_items，区分各状态 |
| 分类销售分布 | 成功明细关联 game_terms 和 CATEGORY 类型的 taxonomy_terms |

模拟支付不产生真实经营收入，报表明确标识模拟成交额。零元领取计入成交及授权数量，但不会增加成交金额；如果以后需要独立的付费销量，可在 API 统计口径中区分。分类允许多选，同一游戏可能归属多个分类，分类金额或销量可能重复归类，不能将各分类之和作为全站总量。历史分类报表按当前分类关系计算，不额外存储历史分类快照。

不单独维护 sales_statistics 或 games.sales_count，初期通过实际订单聚合获得结果。统计接口有性能瓶颈后再按需缓存，缓存失效不改变订单数据。

### 11.2 模块间数据访问

```mermaid
flowchart LR
    Trade[Trade 交易协调] --> Catalog[Catalog 商品校验]
    Trade --> Library[Library 权益及收藏]
    Trade --> Activity[Operation 行为写入服务]
    Trade --> Notification[Notification 任务登记]
    Library --> Catalog
    Reports[Operation 统计查询] --> DB[(MySQL 只读聚合)]
```

各业务模块只通过自己的写入服务修改所属表；Trade 在同一事务中协调 Catalog、Library、Operation 行为写入服务及 Notification。Operation 的统计查询通过专用只读 Mapper 读取业务表，不反向调用交易协调 Service。Notification 根据 payload 生成邮件，不重新执行支付或授权流程。共同身份校验由 User 与 Spring Security 提供；基础设施不反向依赖业务流程。

## 十二、精简性结论及明确排除项

| 不建立的表或组件 | 理由 |
| --- | --- |
| admin、roles、permissions、user_roles | users.role 足以区分当前两个账户角色，无动态权限需求 |
| sessions、refresh_tokens | 单 JWT 认证，不使用会话或刷新令牌 |
| jwt_blacklist | 由 Redis 撤销名单承担 |
| categories、tags、game_categories、game_tags | 已合并为 taxonomy_terms 和 game_terms |
| carts、libraries | 购物车条目和游戏权益本身即可表达对应集合 |
| inventory、shipping、addresses | 数字商品自动授权，不需要实体库存及物流地址 |
| file_storage_types、storage_type | 仅 OSS 存储 |
| sales_statistics | 按真实模拟订单动态聚合 |
| coupons、促销规则中间表 | 当前单游戏定时促销足够 |
| refunds、reviews | 未纳入已确认功能范围 |
| 支付尝试记录表 | 仅成功模拟付款需要持久化流水 |
| 通用任务表、文件事务表 | 邮件专用任务及 OSS 失败补偿已覆盖当前需求 |

设计目标不是让表数量尽可能少，而是在满足课程与已确认功能的前提下，让每个实体有明确职责。保留独立支付表、权益表、邮件任务表及购物车与愿望单的边界。

## 十三、设计验收与后续验证

以下测试场景为实现后的验收计划，并非已运行的测试结果。

| 编号 | 测试场景 | 预期结果 |
| --- | --- | --- |
| DB-01 | 重复用户名、邮箱注册 | 唯一约束拒绝重复账户 |
| DB-02 | 分类与标签同名、同类型重名 | 跨类型允许同名；同类型禁止重名 |
| DB-03 | 重复关联分类、重复主图位置 | 数据库拒绝重复关系或位置 |
| DB-04 | 同游戏并发启用重叠促销 | 仅合法、不重叠的记录提交 |
| DB-05 | 修改原价低于当前或未来有效促销价 | 拒绝不合法更新 |
| DB-06 | 购物车显示旧价后结算 | 返回新报价，要求玩家重新确认 |
| DB-07 | 促销结束后支付未过期订单 | 按订单快照金额支付，仍校验商品状态 |
| DB-08 | 相同幂等标识重复下单 | 相同内容返回原订单，不同内容拒绝 |
| DB-09 | 同一订单并发支付 | 只产生一条成功支付记录及对应权益 |
| DB-10 | 两个订单并发购买同一游戏 | 最多一个成功，冲突交易完整回滚 |
| DB-11 | 多款游戏中某款授权失败 | 不产生部分支付、权益或邮件任务 |
| DB-12 | 支付与管理员下架、归档竞争 | 按商品锁取得顺序及最新状态处理 |
| DB-13 | 支付与取消、超时竞争 | 订单只进入一个终态，不覆盖已完成订单 |
| DB-14 | 改价、改名、归档已售游戏 | 历史价格及名称快照不变，已购游戏仍可查询 |
| DB-15 | 免费游戏领取 | 零元订单、成功流水及授权完整一致 |
| DB-16 | 游客浏览及玩家购买日志 | 游客允许空 user_id，购买日志关联明细且不重复 |
| DB-17 | 注销、修改密码、禁用账户 | 当前 JWT 或账户旧 JWT 按规则失效 |
| DB-18 | Redis 不可用、撤销数据意外丢失 | 受保护接口不绕过认证；恢复时执行签名密钥轮换策略 |
| DB-19 | 缓存过期或删除失败 | 公开数据可回源，支付及权限不依赖旧缓存 |
| DB-20 | SMTP 故障、领取任务后进程崩溃 | 订单不受影响，邮件任务可恢复并有限重试 |
| DB-21 | 旧邮件执行者迟到更新 | claim_token 校验拒绝过期占用的状态修改 |
| DB-22 | OSS 上传失败、数据库失败、并发图片替换 | 原资源不被提前删除，失败对象可补偿清理 |
| DB-23 | 成交额及多分类统计 | 仅统计成功订单，明确零元领取与重复归类口径 |
| DB-24 | 其他玩家读取或修改个人数据 | 后端资源归属检查拒绝越权 |

### 13.1 课程要求对应

| 课程基本功能 | 数据设计支持 |
| --- | --- |
| 注册、登录、注销 | users、JWT 与 Redis 撤销名单 |
| 商品列表、浏览查询 | games、taxonomy_terms、game_terms、game_media、promotions |
| 购物车、付款 | cart_items、orders、order_items、payments |
| 邮件确认交付 | email_tasks |
| 订单状态及历史 | orders、order_items、payments |
| 商品目录管理 | Catalog 五张表及商品归档状态 |
| 后台订单管理 | Trade 交易表 |
| 销售统计报表 | 订单及明细聚合、按需 Redis 缓存 |
| 客户管理、浏览及购买日志 | users、activity_logs |
| 数字游戏特色功能 | game_entitlements、wishlist_items、promotions |

### 13.2 尚待确认和验证的事项

- 模拟支付、无实体库存的数字授权及购买交付邮件是否满足教师最终验收口径，仍需确认；本文不代表已获得教师批准。
- 30 分钟订单期限、1 小时 JWT 有效期、Redis TTL、邮件重试间隔等为初始设计参数，尚未经过实际测试。
- 本文按 ID 路由暂不保留 slug；分类报表采用当前分类关系；商品归档不恢复；新增枚举、默认值、可空性、锁定顺序、邮件领取及重试细节是对已确认方案的实施约定，可在后续设计审查中调整。
- OSS 供应商、SMTP 服务商、具体 MySQL 版本、部署配置及最终查询索引尚待初始化阶段核对。未进行 SQL 执行、并发测试、压测、安全测试及实际部署验证。
- 后续 S1.3 API 设计应使用单 JWT 认证，不设置刷新接口；游戏详情默认按 ID 定位；API 返回状态及数据模型应与本文一致。S1.4 确定工程目录和 Mapper 实现边界，S1.5 统一审查需求、架构、数据库和 API。

## 十四、设计依据

- `Arcadia-S1.1-总体架构设计-V1.2.md`：第五章模块划分、第六章单 JWT 认证、第七章交易与邮件通知、第八章 Redis 与 OSS、十二章 S1.2 同步修订要求。
- S0 需求设计与用户确认的功能边界。
- S1.2 V1.2 数据库设计、数据库设计审查及用户确认的全部 17 项修改。
- 课程材料 `ex.html`、`vb.html`、`实验报告模板.docx`：基本功能、数据库及事务设计、AI 使用规范、测试和在线部署要求。

本文件为独立数据库设计文档，不替代总体架构文件，不包含建表 SQL 或 Java、前端业务实现代码。
