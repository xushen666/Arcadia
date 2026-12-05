# S1.4 · Arcadia 项目工程结构设计

> 文档版本：V1.1（技术版本与工程配置修订版）  
> 所属阶段：S1 系统详细设计 · S1.4 工程结构设计  
> 设计基线：S1.1 V1.3、S1.2 V1.3、S1.3 V1.0  
> 状态：正式工程结构设计，待 S1.5 综合审查及 S3 初始化、实现与验证。  
> 日期：2026-12-04

## 一、设计目标及范围

Arcadia 是面向玩家及运营人员的数字游戏商城，采用 B/S、前后端分离、模块化单体。后端为 Java 25 LTS、Spring Boot 4.2、Spring Security、MyBatis-Plus、MySQL 8.4 LTS、Redis 8.2 Extended、OSS、Spring Mail；前端为 Vue 3、TypeScript、Vite、Vue Router、Pinia、Axios，商城使用 Tailwind CSS/CSS Variables 和自定义组件，后台使用 Element Plus，报表使用 ECharts。单 Vue 工程、单 Maven 工程、六个后端业务模块、14 张业务表、58 个 RESTful API；Docker Compose + Nginx 部署。

本阶段把既有契约落实到目录、类、模块依赖及开发规范，不新增功能、表、接口或中间件，不编写业务代码。单 JWT（无 Refresh Token、Session、自动续期），仅 OSS（无本地文件持久化），不引入 Elasticsearch、微服务、消息中间件。继续使用模拟支付、数字权益自动授权和邮件确认。

### 1.1 本轮已确认事项

| 决策 | 结论 |
| --- | --- |
| Service 与 ServiceImpl 全量分离 | 全部业务 Service 均有接口与唯一初始实现；跨模块调用接口，不直接依赖实现类 |
| 课程交付口径 | 根据用户本轮确认，教师接受模拟支付、无实体库存的数字授权及购买确认邮件；上游文档中对应待确认项在项目决策记录中视为已解决，不代表功能已实现或已通过验收 |

### 1.2 设计原则

- 后端先按业务模块划分，再按技术层组织；管理员接口归属各自业务模块。
- 目录树描述目标结构，按阶段创建实际用到的文件，不生成空壳。Service 接口/实现分离是明确的项目规范，但不再叠加 Facade、Repository、Manager、Domain Service 等重复层。
- DTO/VO 对应正式接口契约；不为每个接口创建重复模型，不直接暴露 Entity。
- MySQL 为权威数据源；跨模块写入通过 Service 进入同一事务；只读聚合有明确例外。
- 不为了减少文件数而合并职责明显不同的组件；也不为了目录整齐而建立无实际职责的组件。

## 二、仓库总体结构

```text
Arcadia/
├── backend/                         # 单 Maven 后端
├── frontend/                        # 单 Vue 前端
├── database/
│   ├── schema.sql                   # 14 张表、约束、索引
│   └── seed.sql                     # 非敏感基础数据
├── deploy/
│   ├── nginx.conf                   # 静态资源、SPA 路由及 API 代理
│   └── redis.conf                   # 持久化、noeviction
├── docs/
│   ├── design/                      # S0、S1.x、S2 等已确认文档
│   ├── testing/                     # test-plan.md、test-results.md、screenshots/
│   ├── deployment.md
│   └── ai-usage.md
├── docker-compose.yml
├── .env.example
├── .gitignore
├── AGENTS.md
└── README.md
```

单仓库便于协调接口、数据库及部署变更，前后端仍独立构建。根目录不建 Maven 聚合 POM。`database/` 为初始化 SQL 的唯一来源；避免在 Spring resources 或 deploy 中复制另一份建表文件。数据库变更产生实际需要时再增加版本化 SQL 目录，维护执行记录与备份，不引入迁移框架作为当前必选依赖。各类生成产物、IDE 私有配置、真实密钥、数据库数据目录和日志不提交 Git。

## 三、后端工程组织

```text
backend/
├── pom.xml
├── Dockerfile
├── .dockerignore
└── src/
    ├── main/
    │   ├── java/com/arcadia/
    │   │   ├── ArcadiaApplication.java
    │   │   ├── user/
    │   │   ├── catalog/
    │   │   ├── trade/
    │   │   ├── library/
    │   │   ├── operation/
    │   │   ├── notification/
    │   │   ├── common/
    │   │   ├── config/
    │   │   └── infrastructure/
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-prod.yml
    │       └── mapper/              # 按模块组织必要 XML
    └── test/
        ├── java/com/arcadia/        # 按业务模块组织测试
        └── resources/application-test.yml
```

### 3.1 三层架构与 Service 分离

```mermaid
flowchart TD
    A[HTTP 请求] --> S[Spring Security]
    S --> C[Controller]
    C --> I[业务 Service 接口]
    I --> J[ServiceImpl]
    J --> M[Mapper]
    M --> D[(MySQL)]
    J --> O[其他模块 Service 接口]
    J --> F[Redis / OSS / SMTP]
```

Controller 接收 DTO、验证输入、取得已验证身份、调用 Service 并返回统一响应；Service 接口公开实际用例和模块协作能力，不继承通用 CRUD 接口作为对外业务契约；ServiceImpl 实现业务规则、归属、事务及协调；Mapper 实现数据访问。Entity 与数据库字段映射，DTO 用于输入，VO 用于输出；三者不是新增业务层。

每个业务 Service 接口置于 `service/`，唯一初始实现置于 `service/impl/`，例如 `PaymentService.java` 与 `PaymentServiceImpl.java`。Controller、其他模块、任务类通过构造器注入接口；实现类不直接作为跨模块依赖。Spring `@Service` 标注实现，`@Transactional` 放在实现的公共事务方法上；内部私有方法与同 Bean 自调用不作为事务代理边界。使用 `TransactionTemplate` 处理确需明确提交/回滚的多阶段流程（见第五章），不为每个方法创建额外的事务 Service。Mapper 按需要使用 MyBatis-Plus BaseMapper；联合主键等场景使用自定义 Mapper，不强制 `IService` / `ServiceImpl` 基类。全量分离不意味着所有配置、过滤器、任务、值对象和技术辅助类都要接口化；若定义名为 `*Service` 的基础设施服务，也按接口/实现组织。单实现不自动意味着更好的扩展性，本项目接受其额外文件成本以保持统一规范及明确模块契约。

### 3.2 业务模块目标目录

以下清单覆盖 20 个业务 Controller、21 对业务 Service/ServiceImpl 和 14 个 Entity；DTO/VO 为当前正式接口的主要具名模型，允许实现时将仅局部使用的小型模型设为嵌套类型；字段、校验和序列化一律遵守 S1.3，不据类名推断接口形状。查询参数简单时直接绑定已校验参数。

#### 3.2.1 User · 用户中心

账户、认证、个人资料、头像和客户管理。

```text
user/
  controller/
    AuthController.java
    ProfileController.java
    AdminUserController.java
  service/
    AuthService.java
    UserService.java
    AvatarService.java
  service/impl/
    AuthServiceImpl.java
    UserServiceImpl.java
    AvatarServiceImpl.java
  mapper/
    UserMapper.java
  entity/
    User.java
  dto/
    RegisterDTO.java
    LoginDTO.java
    UpdateProfileDTO.java
    ChangePasswordDTO.java
    UserQueryDTO.java
    UpdateUserStatusDTO.java
  vo/
    UserBriefVO.java
    UserProfileVO.java
    LoginResultVO.java
    AvatarResultVO.java
    AdminUserVO.java
    CustomerBriefVO.java
  enums/
    UserRole.java
    UserStatus.java
    IdentifierType.java
  security/
    JwtAuthenticationFilter.java
    AuthenticatedUser.java
    SecurityErrorHandler.java
    JwtTokenProvider.java
    TokenRevocationStore.java
```

Auth：注册、登录、注销；User：账户状态、认证版本、资料、密码、客户查询与禁用；Avatar：头像上传替换、引用更新及清理。

认证技术组件：JwtTokenProvider 负责签发和解析 JWT；TokenRevocationStore 负责 Redis 撤销记录，不是第二套账户业务 Service。Filter 根据路径的认证规则调用 UserService 获取当前账户及版本，构造身份上下文（注册、登录跳过旧凭证；可选认证与受保护接口区别处理）；SecurityErrorHandler 与 common 统一响应。AuthService 使用同一已验证账户状态签发，禁止拼接旧密码校验结果与新版本。

#### 3.2.2 Catalog · 游戏目录

公共目录、商品管理、分类标签、促销及游戏媒体。

```text
catalog/
  controller/
    StoreController.java
    GameController.java
    TaxonomyController.java
    AdminGameController.java
    AdminTaxonomyController.java
    AdminPromotionController.java
    AdminMediaController.java
  service/
    GameService.java
    GameQueryService.java
    GamePriceService.java
    TaxonomyService.java
    PromotionService.java
    GameMediaService.java
  service/impl/
    GameServiceImpl.java
    GameQueryServiceImpl.java
    GamePriceServiceImpl.java
    TaxonomyServiceImpl.java
    PromotionServiceImpl.java
    GameMediaServiceImpl.java
  mapper/
    GameMapper.java
    TaxonomyTermMapper.java
    GameTermMapper.java
    GameMediaMapper.java
    PromotionMapper.java
    GameQueryMapper.java
  entity/
    Game.java
    TaxonomyTerm.java
    GameTerm.java
    GameMedia.java
    Promotion.java
  dto/
    GameQueryDTO.java
    AdminGameQueryDTO.java
    CreateGameDTO.java
    UpdateGameDTO.java
    UpdateGameStatusDTO.java
    UpdateGameTermsDTO.java
    AdminTermQueryDTO.java
    CreateTermDTO.java
    UpdateTermDTO.java
    PromotionQueryDTO.java
    CreatePromotionDTO.java
    UpdatePromotionDTO.java
    CreateMediaDTO.java
    UpdateMediaOrderDTO.java
  vo/
    TermVO.java
    AdminTermVO.java
    MediaVO.java
    PromotionViewVO.java
    AdminPromotionVO.java
    GameCardVO.java
    GameDetailVO.java
    AdminGameCardVO.java
    AdminGameDetailVO.java
    HomeResultVO.java
    RelatedGameVO.java
  enums/
    GameStatus.java
    TermType.java
    MediaType.java
    PromotionPhase.java
  cache/
    CatalogCache.java
```

Game：商品创建、属性、状态及分类关系；GameQuery：商城首页、列表、详情、管理查询及内部目录投影；GamePrice：统一有效售价和权威商品锁定/价格读取；Taxonomy：分类标签管理与校验；Promotion：促销区间及价格约束；GameMedia：媒体上传、替换、排序和删除。

CatalogCache 为本模块缓存技术组件（不另立业务 Service），实现公共详情/首页缓存、定向失效及 TTL 限制。GameTermMapper 使用明确联合主键条件，不套用单主键 CRUD。GameQueryMapper 允许只读订单/明细聚合热门与销量；商品管理写入由所属 Mapper 完成。价格计算由 GamePriceService 统一规则，SQL 排序/筛选的有效价格表达需与该规则一致并测试。

#### 3.2.3 Trade · 交易中心

购物车、报价、订单、模拟支付及个人游戏状态聚合。

```text
trade/
  controller/
    CartController.java
    CheckoutController.java
    OrderController.java
    AdminOrderController.java
    GameStateController.java
  service/
    CartService.java
    CheckoutService.java
    OrderService.java
    OrderQueryService.java
    PaymentService.java
    GameStateService.java
  service/impl/
    CartServiceImpl.java
    CheckoutServiceImpl.java
    OrderServiceImpl.java
    OrderQueryServiceImpl.java
    PaymentServiceImpl.java
    GameStateServiceImpl.java
  mapper/
    CartItemMapper.java
    OrderMapper.java
    OrderItemMapper.java
    PaymentMapper.java
  entity/
    CartItem.java
    Order.java
    OrderItem.java
    Payment.java
  dto/
    CheckoutQuoteDTO.java
    CreateOrderDTO.java
    ConfirmedItemDTO.java
    OrderQueryDTO.java
    AdminOrderQueryDTO.java
  vo/
    CartItemVO.java
    CartResultVO.java
    QuoteItemVO.java
    QuoteVO.java
    PurchaseConflictsVO.java
    PurchaseConflictVO.java
    OrderSummaryVO.java
    OrderLineVO.java
    PaymentViewVO.java
    OrderDetailVO.java
    AdminOrderSummaryVO.java
    AdminOrderDetailVO.java
    PaymentResultVO.java
    GameStateVO.java
  enums/
    OrderStatus.java
    PaymentMethod.java
  task/
    OrderExpirationTask.java
```

Cart：购物车及已购条目清理；Checkout：报价及统一购买条件校验；Order：下单幂等、取消、超时；OrderQuery：个人/后台订单查询及 payable；Payment：支付事务与授权协调；GameState：批量 owned/inCart/wishlisted。

订单状态持久化只允许 PENDING → COMPLETED/CANCELLED，支付失败保持 PENDING；不设支付网关、退款或真实回调。OrderExpirationTask 调用 OrderService 超时取消方法，不直接写 Mapper。

#### 3.2.4 Library · 游戏收藏

游戏权益与愿望单。

```text
library/
  controller/
    LibraryController.java
    WishlistController.java
  service/
    LibraryService.java
    WishlistService.java
  service/impl/
    LibraryServiceImpl.java
    WishlistServiceImpl.java
  mapper/
    GameEntitlementMapper.java
    WishlistItemMapper.java
  entity/
    GameEntitlement.java
    WishlistItem.java
  dto/
    LibraryQueryDTO.java
    WishlistQueryDTO.java
  vo/
    LibraryItemVO.java
    LibraryDetailVO.java
    WishlistItemVO.java
```

Library：权益查询、批量拥有校验、交易内授权及已购详情；Wishlist：收藏、批量查询、已购收藏清理。

已购游戏即使下架、归档仍可查询；不调用公开详情接口产生 VIEW 日志。WishlistItemVO 字段契约与 CartItem 相同，但独立定义，不继承 Trade 模型。

#### 3.2.5 Operation · 运营管理

浏览、购买记录与只读统计。

```text
operation/
  controller/
    StatisticsController.java
    ActivityLogController.java
  service/
    StatisticsService.java
    ActivityLogService.java
  service/impl/
    StatisticsServiceImpl.java
    ActivityLogServiceImpl.java
  mapper/
    StatisticsMapper.java
    ActivityLogMapper.java
  entity/
    ActivityLog.java
  dto/
    ReportRangeDTO.java
    ReportQueryDTO.java
    ActivityLogQueryDTO.java
  vo/
    ReportRangeVO.java
    OverviewVO.java
    SalesDayVO.java
    GameSalesVO.java
    CategorySalesVO.java
    SalesReportVO.java
    BrowseRankVO.java
    BrowseReportVO.java
    ActivityLogVO.java
  enums/
    ActivityType.java
```

ActivityLog：浏览记录、交易内购买日志、管理查询；Statistics：运营总览、销量/成交额、浏览热度与时区聚合。

StatisticsMapper 只读聚合；不建统计快照表、不修改交易数据、不反向调用 Trade。VIEW 记录失败按 API-14 返回 503；购买日志失败随支付回滚。

#### 3.2.6 Notification · 通知中心

购买确认邮件任务登记、发送、恢复及管理。

```text
notification/
  controller/
    AdminEmailTaskController.java
  service/
    EmailTaskService.java
    EmailSendService.java
  service/impl/
    EmailTaskServiceImpl.java
    EmailSendServiceImpl.java
  mapper/
    EmailTaskMapper.java
  entity/
    EmailTask.java
  dto/
    EmailTaskQueryDTO.java
  vo/
    EmailTaskBriefVO.java
    EmailTaskVO.java
    EmailContentVO.java
    EmailTaskDetailVO.java
  enums/
    EmailStatus.java
    EmailType.java
  task/
    EmailDispatchTask.java
```

EmailTask：任务创建、列表/详情、领取、条件更新及人工重发；EmailSend：快照渲染、SMTP 发送、发送预算协调。

EmailTaskVO 与 EmailTask Entity 区分；payload 内部快照由 EmailContentVO 对应字段描述（可使用专用内部记录），不直接暴露任意 JSON。EmailDispatchTask 调用服务，不直接发 SQL 或执行业务重试循环。

### 3.3 公共代码与基础设施

```text
common/
├── result/Result.java
├── result/PageResult.java
├── exception/BusinessException.java
├── exception/ErrorCode.java
├── exception/GlobalExceptionHandler.java
├── validation/ValidationErrors.java
├── validation/FieldError.java
└── web/RequestIdFilter.java
config/
├── SecurityConfig.java
├── MybatisPlusConfig.java
├── RedisConfig.java
├── JacksonConfig.java
├── OssConfig.java
└── OpenApiConfig.java             # S3 核对兼容版本后按需建立
infrastructure/
├── redis/
│   ├── RedisKey.java
│   └── RateLimiter.java
└── storage/
    ├── FileStorageService.java
    ├── impl/FileStorageServiceImpl.java
    ├── ImageValidator.java
    ├── ObjectReferenceMapper.java
    └── ObjectCleanup.java
```

- `Result<T>` 固定 code、message、data、requestId；`PageResult<T>` 固定 items、total、page、pageSize、totalPages。使用真实 HTTP 状态，不把错误统一返回 200。错误详情按 S1.3；删除成功 200 + data=null。RequestIdFilter 位于安全链前，确保认证失败也有服务端 requestId，日志关联但不记录凭证；认证过滤器/入口处理与 MVC 异常处理共用错误响应约定。
- JacksonConfig 集中严格 JSON 校验与类型规则（按契约选择性序列化 ID/金额，不把所有 Long/BigDecimal 无差别转换），分页、排序、日期等必要复用按需实现，不创建全局 DTO、VO 或工具类大全。自动配置够用时不额外建配置类。
- `FileStorageService` 为唯一 OSS 服务接口及实现，不增加 LocalStorage 或策略工厂。`ObjectReferenceMapper` 是明确的跨表只读技术查询例外，直接查询 users.avatar_key、game_media.object_key 是否仍被引用，不依赖业务包或其他 Mapper，不写任何业务表；XML 放 mapper/infrastructure/。ObjectCleanup 只负责引用检查、删除时机和清理记录，业务服务负责实际业务引用更新。选择这个独立只读查询是为避免 User/Catalog 双向依赖，并不新增业务模块或表。
- RedisKey 统一命名；RateLimiter 原子计数/过期。认证撤销、限流、展示缓存按命名空间隔离。Redis SDK 直接使用 Spring Redis API，不做重复通用 CRUD 包装。SMTP 仅 Notification 使用，EmailSendServiceImpl 直接调用 JavaMailSender，无通用 MailUtil。

### 3.4 Mapper XML

`resources/mapper/{user,catalog,trade,library,operation,notification,infrastructure}/`；只在有自定义 SQL 时建立同名 XML，如 GameQueryMapper.xml、GameTermMapper.xml、OrderMapper.xml、StatisticsMapper.xml、EmailTaskMapper.xml、ObjectReferenceMapper.xml。namespace 对应 Java 全限定名。初始配置扫描六个业务包及明确的只读技术 Mapper（按注解或明确包路径），加载 `classpath*:/mapper/**/*.xml`。避免无条件扫描所有接口。常规 CRUD 复用 MyBatis-Plus；复杂联表、分页、锁定读、原子条件更新用明确 SQL。不得在 Mapper 组织交易流程；不为每张表预建空 XML。

## 四、API 与代码归属

下表由 S1.3 第三章 58 条接口总表逐项核对；路径均省略 `/api/v1`。Service 为入口接口，实际注入对应实现；可调用其他所属模块 Service。请求对象为 S1.4 命名，响应列保留 S1.3 逻辑模型及 HTTP 状态（不是另行定义 JSON）。

### User（11 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 01 | POST `/auth/register` | PUBLIC | AuthController | AuthService | RegisterDTO | `201 UserProfile` |
| 02 | POST `/auth/login` | PUBLIC | AuthController | AuthService | LoginDTO | `200 LoginResult` |
| 03 | POST `/auth/logout` | AUTH | AuthController | AuthService | Bearer JWT | `200 null` |
| 04 | GET `/me/profile` | AUTH | ProfileController | UserService | — | `200 UserProfile` |
| 05 | PATCH `/me/profile` | AUTH | ProfileController | UserService | UpdateProfileDTO | `200 UserProfile` |
| 06 | PUT `/me/password` | AUTH | ProfileController | UserService | ChangePasswordDTO | `200 null` |
| 07 | PUT `/me/avatar` | AUTH | ProfileController | AvatarService | MultipartFile file | `200 AvatarResult` |
| 08 | DELETE `/me/avatar` | AUTH | ProfileController | AvatarService | — | `200 null` |
| 09 | GET `/admin/users` | ADMIN | AdminUserController | UserService | UserQueryDTO | `200 Page<AdminUser>` |
| 10 | GET `/admin/users/{userId}` | ADMIN | AdminUserController | UserService | Path ID | `200 AdminUser` |
| 11 | PATCH `/admin/users/{userId}/status` | ADMIN | AdminUserController | UserService | Path ID + UpdateUserStatusDTO | `200 AdminUser` |

### Catalog（22 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 12 | GET `/store/home` | PUBLIC | StoreController | GameQueryService | — | `200 HomeResult` |
| 13 | GET `/games` | PUBLIC | GameController | GameQueryService | GameQueryDTO | `200 Page<GameCard>` |
| 14 | GET `/games/{gameId}` | PUBLIC | GameController | GameQueryService | Path ID | `200 GameDetail` |
| 15 | GET `/taxonomy` | PUBLIC | TaxonomyController | TaxonomyService | Query TermType（可选） | `200 Term[]` |
| 16 | GET `/admin/games` | ADMIN | AdminGameController | GameQueryService | AdminGameQueryDTO | `200 Page<AdminGameCard>` |
| 17 | POST `/admin/games` | ADMIN | AdminGameController | GameService | CreateGameDTO | `201 AdminGameDetail` |
| 18 | GET `/admin/games/{gameId}` | ADMIN | AdminGameController | GameQueryService | Path ID | `200 AdminGameDetail` |
| 19 | PATCH `/admin/games/{gameId}` | ADMIN | AdminGameController | GameService | Path ID + UpdateGameDTO | `200 AdminGameDetail` |
| 20 | PATCH `/admin/games/{gameId}/status` | ADMIN | AdminGameController | GameService | Path ID + UpdateGameStatusDTO | `200 AdminGameDetail` |
| 21 | PUT `/admin/games/{gameId}/terms` | ADMIN | AdminGameController | GameService | Path ID + UpdateGameTermsDTO | `200 AdminGameDetail` |
| 22 | DELETE `/admin/games/{gameId}` | ADMIN | AdminGameController | GameService | Path ID | `200 null` |
| 23 | GET `/admin/taxonomy` | ADMIN | AdminTaxonomyController | TaxonomyService | AdminTermQueryDTO | `200 Page<AdminTerm>` |
| 24 | POST `/admin/taxonomy` | ADMIN | AdminTaxonomyController | TaxonomyService | CreateTermDTO | `201 AdminTerm` |
| 25 | PATCH `/admin/taxonomy/{termId}` | ADMIN | AdminTaxonomyController | TaxonomyService | Path ID + UpdateTermDTO | `200 AdminTerm` |
| 26 | DELETE `/admin/taxonomy/{termId}` | ADMIN | AdminTaxonomyController | TaxonomyService | Path ID | `200 null` |
| 27 | GET `/admin/promotions` | ADMIN | AdminPromotionController | PromotionService | PromotionQueryDTO | `200 Page<AdminPromotion>` |
| 28 | POST `/admin/promotions` | ADMIN | AdminPromotionController | PromotionService | CreatePromotionDTO | `201 AdminPromotion` |
| 29 | PATCH `/admin/promotions/{promotionId}` | ADMIN | AdminPromotionController | PromotionService | Path ID + UpdatePromotionDTO | `200 AdminPromotion` |
| 30 | POST `/admin/games/{gameId}/media` | ADMIN | AdminMediaController | GameMediaService | Path ID + CreateMediaDTO（multipart） | `201 Media` |
| 31 | PUT `/admin/games/{gameId}/media/{mediaId}` | ADMIN | AdminMediaController | GameMediaService | Path 两个 ID + MultipartFile file | `200 Media` |
| 32 | PUT `/admin/games/{gameId}/media/order` | ADMIN | AdminMediaController | GameMediaService | Path ID + UpdateMediaOrderDTO | `200 Media[]（全部截图，按新顺序）` |
| 33 | DELETE `/admin/games/{gameId}/media/{mediaId}` | ADMIN | AdminMediaController | GameMediaService | Path 两个 ID | `200 null` |

### Trade（13 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 34 | GET `/me/cart` | PLAYER | CartController | CartService | — | `200 CartResult` |
| 35 | PUT `/me/cart/items/{gameId}` | PLAYER | CartController | CartService | Path ID | `200 CartItem` |
| 36 | DELETE `/me/cart/items/{gameId}` | PLAYER | CartController | CartService | Path ID | `200 null` |
| 37 | DELETE `/me/cart/items` | PLAYER | CartController | CartService | — | `200 null` |
| 38 | POST `/me/checkout/quote` | PLAYER | CheckoutController | CheckoutService | CheckoutQuoteDTO | `200 Quote` |
| 39 | POST `/me/orders` | PLAYER | OrderController | OrderService | Idempotency-Key + CreateOrderDTO（含 ConfirmedItemDTO） | `201 OrderDetail；相同请求重放 200 OrderDetail` |
| 40 | GET `/me/orders` | PLAYER | OrderController | OrderQueryService | OrderQueryDTO | `200 Page<OrderSummary>` |
| 41 | GET `/me/orders/{orderNo}` | PLAYER | OrderController | OrderQueryService | Path orderNo | `200 OrderDetail` |
| 42 | POST `/me/orders/{orderNo}/pay` | PLAYER | OrderController | PaymentService | Path orderNo | `200 PaymentResult` |
| 43 | POST `/me/orders/{orderNo}/cancel` | PLAYER | OrderController | OrderService | Path orderNo | `200 OrderDetail` |
| 44 | GET `/admin/orders` | ADMIN | AdminOrderController | OrderQueryService | AdminOrderQueryDTO | `200 Page<AdminOrderSummary>` |
| 45 | GET `/admin/orders/{orderNo}` | ADMIN | AdminOrderController | OrderQueryService | Path orderNo | `200 AdminOrderDetail` |
| 46 | GET `/me/game-states` | PLAYER | GameStateController | GameStateService | Query gameIds | `200 GameState[]` |

### Library（5 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 47 | GET `/me/library` | PLAYER | LibraryController | LibraryService | LibraryQueryDTO | `200 Page<LibraryItem>` |
| 48 | GET `/me/library/{gameId}` | PLAYER | LibraryController | LibraryService | Path ID | `200 LibraryDetail` |
| 49 | GET `/me/wishlist` | PLAYER | WishlistController | WishlistService | WishlistQueryDTO | `200 Page<WishlistItem>` |
| 50 | PUT `/me/wishlist/items/{gameId}` | PLAYER | WishlistController | WishlistService | Path ID | `200 WishlistItem` |
| 51 | DELETE `/me/wishlist/items/{gameId}` | PLAYER | WishlistController | WishlistService | Path ID | `200 null` |

### Operation（4 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 52 | GET `/admin/statistics/overview` | ADMIN | StatisticsController | StatisticsService | ReportRangeDTO | `200 Overview` |
| 53 | GET `/admin/statistics/sales-report` | ADMIN | StatisticsController | StatisticsService | ReportQueryDTO | `200 SalesReport` |
| 54 | GET `/admin/statistics/browse-ranking` | ADMIN | StatisticsController | StatisticsService | ReportQueryDTO | `200 BrowseReport` |
| 55 | GET `/admin/activity-logs` | ADMIN | ActivityLogController | ActivityLogService | ActivityLogQueryDTO | `200 Page<ActivityLog>` |

### Notification（3 个接口）

| API | 方法与路径 | 权限 | Controller | Service | 请求模型/参数 | S1.3 成功响应 |
| --- | --- | --- | --- | --- | --- | --- |
| 56 | GET `/admin/email-tasks` | ADMIN | AdminEmailTaskController | EmailTaskService | EmailTaskQueryDTO | `200 Page<EmailTask>` |
| 57 | GET `/admin/email-tasks/{taskId}` | ADMIN | AdminEmailTaskController | EmailTaskService | Path ID | `200 EmailTaskDetail` |
| 58 | POST `/admin/email-tasks/{taskId}/retry` | ADMIN | AdminEmailTaskController | EmailTaskService | Path ID | `200 EmailTask` |

### 4.1 数据对象及跨模块复用

- 请求 DTO 对应 S1.3 白名单：GameWrite 逻辑契约拆为 CreateGameDTO 和 UpdateGameDTO；创建必填 name、originalPrice，PATCH 保留字段存在性。其他 PATCH 同样区分缺失与显式 null，拒绝空更新、不可空字段 null、未知字段、重复 JSON 属性及错误类型。可通过显式字段存在标记或 JSON 节点到类型化 DTO 的解析实现，不用普通可空属性直接覆盖、不引入通用 Patch 框架。UpdateProfileDTO 仅允许 nickname；更新账户状态禁止公开角色字段。
- Java VO 采用对应逻辑模型名称加 VO 后缀（如 GameCardVO、PaymentViewVO、EmailTaskVO）；模型复用不意味着 Java 继承。Catalog 持有 TermVO、MediaVO、RelatedGameVO，Library/Trade 可复用其只读投影；User 持有 CustomerBriefVO，Notification 持有 EmailTaskBriefVO，Trade 可通过只读服务获取并组合。Catalog 不导入 Trade 的 VO、Entity 或 Service；Notification 不导入 Trade 的 Order Entity，而是接收订单 ID、收件人及自身 EmailContent 快照。
- `ReportRangeDTO` 为查询参数，`ReportRangeVO` 为输出；`ReportQueryDTO` 增加 limit，仅用于 API-53/54。简单筛选和路径参数无须独立 DTO，但校验规则不减少。`CreateMediaDTO` 仅用于 multipart 绑定；替换只接收 file。前端 TypeScript 使用原逻辑模型名称。
- ID 后端 Long、JSON 字符串（正整数、无前导零、范围受限）；Money 后端 BigDecimal，JSON 两位小数字符串；TotalMoney 不受单字段上限限制；Date/Time 严格按 S1.3，UTC 持久化、前端转换。枚举映射固定数据库数值及 API 大写字符串，不使用 ordinal；布尔、分页、排序、数组、时间范围遵守原契约。响应中的可空值明确为 null，空数组为 []。禁止返回密码哈希、内部占用标识、OSS 密钥等。

## 五、模块依赖与核心一致性

### 5.1 业务服务依赖

```mermaid
flowchart LR
    Trade --> Catalog
    Trade --> Library
    Trade --> Operation
    Trade --> Notification
    Trade --> User
    Library --> Catalog
    Catalog --> Operation
    User --> Infra[公共基础设施]
    Catalog --> Infra
    Trade --> Infra
    Library --> Infra
    Operation --> Infra
    Notification --> Infra
```

箭头为允许的业务服务调用方向，不表示每次请求必经所有模块。认证上下文由 Spring Security 提供，配置层组装组件，不形成业务反向调用。跨模块写入只能通过所属 Service 接口，不能直接注入对方 Mapper、ServiceImpl 或 Controller。禁止 Catalog/Library/Operation/Notification 反向调用 Trade；Operation 不调用 Catalog 业务服务；User 不依赖交易业务。

| 调用方 → 被调用方 | 允许能力 | 约束 |
| --- | --- | --- |
| Trade → Catalog | GamePriceService 锁定商品、权威价格；GameQueryService 内部商品投影；GameQueryService 的缓存失效入口 | 锁定读加入调用方事务；支付使用历史快照，不重算成交价 |
| Trade → Library | LibraryService 批量权益查询及发放；WishlistService 查询及清理 | 发放和清理加入交易事务，禁止独立提交 |
| Trade → Operation | ActivityLogService 登记购买日志；StatisticsService 按需失效统计缓存 | 购买日志加入交易事务；统计缓存默认不启用 |
| Trade → Notification | EmailTaskService 登记任务、获取邮件摘要 | 登记加入交易事务，查询不触发发送 |
| Trade → User | UserService 查询购买者摘要和邮箱 | 最小字段、内部调用不暴露任意账户资料 |
| Library → Catalog | 内部目录查询、商品锁及价格规则 | 不调用公开详情记录 VIEW；允许返回已有权益对应归档商品 |
| Catalog → Operation | ActivityLogService 记录成功商城详情 VIEW | 缓存命中也记录；记录失败返回 503 |

模块内同样禁止 Bean 循环依赖：GameQueryService、GameService、PromotionService、GameMediaService 均可使用价格及 CatalogCache 组件，GamePriceService 不反向依赖这些服务；OrderService/PaymentService 可用 CheckoutService、OrderQueryService，后两者不得反向调用写入服务；GameStateService 聚合 CartService/LibraryService/WishlistService 查询。订单查询直接基于 Mapper 与允许的只读服务，不重新执行支付。AvatarService 不依赖 AuthService；EmailDispatchTask 负责调度，EmailSendService 与 EmailTaskService 不相互循环调用。

### 5.2 数据所有权（14 张表）

| 模块 | 表 | Entity / Mapper |
| --- | --- | --- |
| User | `users` | User / UserMapper |
| Catalog | `games` | Game / GameMapper |
| Catalog | `taxonomy_terms` | TaxonomyTerm / TaxonomyTermMapper |
| Catalog | `game_terms` | GameTerm / GameTermMapper |
| Catalog | `game_media` | GameMedia / GameMediaMapper |
| Catalog | `promotions` | Promotion / PromotionMapper |
| Trade | `cart_items` | CartItem / CartItemMapper |
| Trade | `orders` | Order / OrderMapper |
| Trade | `order_items` | OrderItem / OrderItemMapper |
| Trade | `payments` | Payment / PaymentMapper |
| Library | `game_entitlements` | GameEntitlement / GameEntitlementMapper |
| Library | `wishlist_items` | WishlistItem / WishlistItemMapper |
| Operation | `activity_logs` | ActivityLog / ActivityLogMapper |
| Notification | `email_tasks` | EmailTask / EmailTaskMapper |

只读例外：Catalog 的 GameQueryMapper 查询已完成订单与明细用于热门/销量排序；Operation 的 StatisticsMapper、ActivityLogMapper 按报表与日志展示需求联表；其他模块必要的分页筛选、当前目录/订单摘要等只读投影可在需求明确时使用本模块自定义查询，禁止通过外模块 Mapper 绕过所有权。OSS 引用检查使用 ObjectReferenceMapper。Notification 的邮件任务列表可只读获取订单号，不调用 Trade。所有跨表查询需参数绑定、列白名单和测试；不得写入他模块表。

### 5.3 交易事务

```mermaid
flowchart TD
    A[OrderController.pay] --> B[PaymentServiceImpl]
    B --> C[同一 MySQL 事务：锁订单、检查归属和状态]
    C --> D[按游戏 ID 升序加锁、再次检查期限和权益]
    D --> E[成功流水及权益]
    E --> F[购买日志、购物车与愿望单清理]
    F --> G[订单完成及邮件任务登记]
    G --> H{提交结果}
    H -->|成功| I[返回 PaymentResult、提交后缓存失效]
    H -->|失败| J[整笔回滚]
    I --> K[后台任务独立发送邮件]
```

- CheckoutService 提供报价和购买条件计算，OrderServiceImpl 创建订单时在商品锁下使用权威当前读并重新核对逐款确认价；订单快照不可改。幂等键重复且内容一致返回原订单 200，不同内容 409。`createOrder` 作为非事务协调入口，以 TransactionTemplate 包裹创建操作；唯一约束冲突在事务回滚之后才重新查询、比较已有结果；只识别目标约束，不吞掉其他数据库错误。
- PaymentServiceImpl 使用明确事务边界；先核对归属，再检查状态。已完成订单重放原流水；待支付按订单→游戏 ID 升序→关联记录加锁，获得游戏锁后再次判断 `now < expiresAt`。取消和定时超时任务竞争同一订单锁。选择 S1.2/S1.3 已允许的“事务内提交超时取消、事务外映射 ORDER_EXPIRED”方案：事务返回结果标识而不是抛出会撤销更新的异常；如果取消提交失败不得声称已取消。其他冲突整笔回滚。受控测试模拟失败，不新增公网支付结果参数；零元 FREE_CLAIM 同样登记完整交易。
- 授权、购买日志、邮件任务、已购条目清理均加入同一 MySQL 事务（默认 REQUIRED；关键内部写入可要求已有事务）。不使用 REQUIRES_NEW 分别提交。任何核心步骤失败全部回滚，重试在整笔事务回滚后进行。事务完成后定向失效缓存，失败记录并允许短 TTL 收敛，不能将已提交支付误报成明确失败。
- 游戏改价、促销、上下架/归档以及购物车/愿望单新增使用相同商品锁定规则。GamePriceService 的锁定读能力必须在已有事务中调用且锁保持到提交（可通过 MANDATORY 或显式事务断言防止误用）；不从普通缓存判断成交、权益或权限。测试真实 MySQL 的当前读、唯一约束、死锁及并发竞争。

### 5.4 OSS 生命周期

AvatarServiceImpl / GameMediaServiceImpl 负责鉴权、内容检测和唯一 Key 生成，先上传新对象，再在短数据库事务内锁定实际业务行、读取旧引用并更新。网络调用不放进持有数据库锁的事务。使用 TransactionTemplate 区分已提交、确定失败及提交结果不确定；确定失败补偿新对象，不确定先查询权威引用再决定。提交后使相关缓存失效，由 ObjectCleanup 核实两个引用来源均无引用且缓存/签名 URL 使用期结束才删除旧对象。无法立即安全删除或删除失败时保留可追踪的待清理日志，由运维核对后清理，不新增持久化任务表；不得在重启后假定日志内对象可直接删除。Key 永不重新分配给其他业务记录。

文件规则继承 S1.3：JPEG/PNG/WebP 实际检测并解码；游戏图≤10 MiB、头像≤2 MiB，单边及总像素限制按原契约；Nginx 与 Spring multipart 限制考虑封装开销。仅 OSS；凭证不暴露前端，不开放任意 Key 删除、通用上传或远程 URL 导入。静态品牌素材不等于用户上传存储。

### 5.5 邮件任务

EmailDispatchTask 定时调度，EmailTaskServiceImpl 短事务原子领取 PENDING 到期任务、设置 claim_token 和 lease_until 并提交；EmailSendServiceImpl 读取快照后调用 SMTP，发送完成再由 EmailTaskService 条件更新 SENDING + claim_token。恢复超时占用也用条件更新，拒绝旧执行者覆盖。发送按收件地址及全局限流，预算不足延后领取，不消耗重试次数。首次发送加最多 3 次自动重试（1/5/15 分钟），领取重试时消耗预算；管理员仅可对 FAILED 原子安排新有限周期，复用原任务、原地址和快照。SMTP 接受为 SENT，不承诺准确一次投递或已到收件箱。发送失败不撤销交易；不新增 MQ 或通用调度平台。

### 5.6 安全、Redis 与浏览日志

JWT 固定初始 3600 秒，签名、算法、发行方、受众、时间声明、Redis jti 撤销、MySQL 账户状态/角色/auth_version 均验证。登录注册不依赖旧 JWT；公开商城无 JWT 按游客、明确无效 JWT 返回 401、认证依赖不可用时匿名降级；受保护接口依赖故障返回 503，不能跳过校验。注销成功以 Redis 写入为前提；密码修改、禁用、角色变化同事务更新认证版本。Redis 在 S3 引入，安全状态命名空间与普通缓存区分，noeviction、持久化、容量监控；撤销完整性无法确认时暂停认证，轮换密钥后恢复。登录/注册/下单/邮件等限流按 S1.3；阈值在部署验证。

公共缓存只含公共商品字段；详情 TTL 初始 5 分钟、首页 2 分钟，不跨已知促销时间边界；统计默认直接 SQL，确有需求再按范围/时区/筛选缓存 1 分钟。`CatalogCache` 仅处理缓存，不记录浏览行为。API-14 每次成功请求（包括命中缓存）由 GameQueryServiceImpl 调用 ActivityLogService 记录 VIEW；写入失败返回 503 并记运维日志；内部商品查询、已购详情不记录商城 VIEW。HTTP 响应默认 no-store。

## 六、前端工程结构

```text
frontend/
├── package.json
├── package-lock.json / pnpm-lock.yaml  # 二选一，按实际工具保留
├── vite.config.ts
├── tsconfig.json
├── index.html
├── Dockerfile
├── .dockerignore
├── public/                        # 仅自带静态资源
└── src/
    ├── main.ts
    ├── App.vue
    ├── api/
    │   ├── request.ts
    │   ├── user.ts
    │   ├── catalog.ts
    │   ├── trade.ts
    │   ├── library.ts
    │   ├── operation.ts
    │   └── notification.ts
    ├── types/                     # common.ts + 同名六模块类型文件
    ├── router/
    │   ├── index.ts
    │   ├── store.ts
    │   ├── admin.ts
    │   └── guard.ts
    ├── stores/
    │   ├── auth.ts
    │   ├── cart.ts
    │   └── theme.ts
    ├── layouts/
    │   ├── StoreLayout.vue
    │   └── AdminLayout.vue
    ├── views/
    │   ├── store/
    │   ├── admin/
    │   ├── auth/
    │   └── error/
    ├── components/
    │   ├── common/
    │   ├── store/
    │   └── admin/
    ├── composables/
    │   ├── useCheckout.ts
    │   └── useGameStates.ts
    ├── styles/
    │   ├── index.css
    │   ├── tokens.css
    │   └── theme.css
    ├── utils/format.ts
    └── assets/images/
```

### 6.1 页面与路由组织

以下是功能映射，不是最终页面数量；S2 确认哪些页面以弹窗、抽屉或子区域呈现，不强制每项功能独立路由。

| 目录 | 页面或区域候选 | 主要 API |
| --- | --- | --- |
| views/auth | LoginView、RegisterView | 01–02 |
| views/store | HomeView、BrowseView、GameDetailView | 12–15、46 |
| views/store | CartView、CheckoutView、PaymentResultView | 34–39、42、41 |
| views/store | OrdersView、OrderDetailView | 40–43 |
| views/store | LibraryView、LibraryDetailView、WishlistView | 47–51、35、46 |
| views/store | ProfileView（含头像与密码） | 03–08 |
| views/admin | DashboardView、SalesReportView（含浏览排行） | 52–54 |
| views/admin | GameManageView、GameEditView（含推荐、媒体及分类关联） | 16–22、30–33 |
| views/admin | TaxonomyManageView、PromotionManageView | 23–29 |
| views/admin | OrderManageView、OrderDetailView | 44–45 |
| views/admin | UserManageView、UserDetailView、ActivityLogView | 09–11、55 |
| views/admin | EmailTaskView（列表、详情及失败重发） | 56–58 |
| views/error | ForbiddenView、NotFoundView | 路由异常 |

商城路由候选 `/`、`/browse`、`/games/:gameId`、`/cart`、`/checkout`、`/orders/:orderNo`、`/library`、`/wishlist`、`/profile`；后台 `/admin` 及相应子路由。游客可浏览、玩家功能要求 PLAYER、后台要求 ADMIN；个人中心及注销适用于 AUTH。路由守卫仅改善体验，不代替后端角色和归属验证。

### 6.2 API、状态、组件

API 及 types 与六模块一一对应，不为每个接口建文件。`request.ts` 统一 Axios baseURL `/api/v1`、Bearer 头、JSON 响应/错误解析、网关非 JSON 错误与认证异常；登录注册不携带旧 JWT，401 仅清除该请求使用且仍为当前的凭证，403/404/503/网络错误不误注销；密码修改后重新登录；注销网络异常不声称服务端撤销成功。`auth.ts` 保存单 JWT 至 sessionStorage，恢复账户信息；`cart.ts` 管理跨页展示与数量并与服务端同步；`theme.ts` 持久化非敏感主题偏好至 localStorage，默认跟随系统。页面数据优先页面局部状态，不机械建立六个 Store。

`useCheckout` 管理逐款确认价、创建订单幂等键、请求重放与结果恢复；相同下单请求复用原键及原内容，价格或购买集合变化生成新键。支付响应不明查询原订单，COMPLETED 显示原结果、PENDING 且 payable=true 可重试，CANCELLED 不重试；查询失败明示暂无法确认。必要时保留当前待确认下单请求/订单号供刷新恢复，按账户隔离、注销清理，不记录敏感数据。`useGameStates` 通过 Trade 批量查询个人状态，登录切换时清空旧数据，不进入公共缓存。TypeScript ID/Money/TotalMoney/Date/Time 使用 string，Count/Int 使用 number，Enum 用字符串联合类型，按契约声明 null，金额不以浮点决定成交。

公共组件候选：ThemeToggle、LoadingState、EmptyState、ErrorState、PriceDisplay；商城 StoreHeader、StoreFooter、GameCard、GameGrid、GameCarousel、GameMediaGallery；后台 AdminSidebar、AdminHeader、MediaUploader、SalesChart。仅实际复用或复杂页面拆分时创建；不封装全部 Element Plus 组件，不提前建通用组件库。金额展示在 format.ts 中，只有确实需要精确比较再建立 money.ts。主题变量使用语义命名，商城、Element Plus、ECharts 均适配双主题，具体视觉 token 在 S2 确认。前端不保存用户上传文件到项目目录，不渲染不可信 HTML。

## 七、配置、数据库与部署

S3 修订采用 Spring Boot 4.2 WebMVC Starter、Jackson 3、Boot 4 专用 MyBatis-Plus Starter 及对应 MVC/Security 测试模块；本地宿主机 Maven/Vite 连接容器 MySQL `127.0.0.1:3307`（容器 3306）和 Redis `127.0.0.1:6380`（容器 6379），不占用用户已有数据库端口。Swagger/OpenAPI 仅开发环境开放，生产默认关闭。正式部署仍使用容器内部端口与同源 HTTPS；详细版本与运行验收见 S3 V1.1。

| 文件 | 职责 |
| --- | --- |
| application.yml | 公共参数、环境变量引用、Mapper XML、UTC、请求限制等 |
| application-dev.yml | 本地开发配置（无明文密钥） |
| application-prod.yml | 生产安全与运行配置；Swagger UI 默认关闭或限制访问 |
| application-test.yml | 独立测试数据源及测试依赖配置 |
| .env.example | 变量名与非敏感占位值；真实 .env 不提交 |
| schema.sql / seed.sql | DDL、初始非敏感数据，按依赖顺序执行 |
| backend/Dockerfile | Maven 构建与 Java 25 LTS 运行镜像 |
| frontend/Dockerfile | Vue 构建后复制到 Nginx 镜像 |
| deploy/nginx.conf | HTTPS、SPA 回退、保留 /api/v1 前缀转发、上传限制、CSP |
| deploy/redis.conf | noeviction、持久化、安全配置 |
| docker-compose.yml | Nginx/Vue、后端、MySQL、Redis 四个服务 |

本地可用 Maven + Vite、容器 MySQL/Redis；Vite Proxy 保持同源路径。Compose `.env` 不等同于 Spring Boot 自动加载的配置文件，需明确环境变量传递。生产由 Nginx 提供静态资源与 HTTPS，后端 8080、MySQL 3306、Redis 6379 只走内部容器网络，不公开；OSS/SMTP 外部服务；MySQL 和 Redis 独立持久卷及备份、日志、自动重启、证书维护。前端镜像需明确 nginx.conf 的构建上下文或运行时挂载，避免 Dockerfile 跨上下文复制。SQL 仅初次创建数据卷时自动执行；已存在数据卷不得通过重跑 schema 或删除卷来更新。管理员安全初始化方式在 S3 确定，不能提交真实测试口令或默认生产密码。开发、测试、生产 OSS 使用独立 Bucket/前缀。具体依赖版本、包管理器及服务商在初始化时核对；只保留对应锁文件，不强行引入新框架。

## 八、测试、文档与开发规范

### 8.1 测试目录与场景

```text
backend/src/test/java/com/arcadia/
├── user/AuthServiceTest.java
├── user/AuthIntegrationTest.java
├── catalog/GamePriceServiceTest.java
├── catalog/CatalogIntegrationTest.java
├── trade/CheckoutServiceTest.java
├── trade/OrderIntegrationTest.java
├── trade/PaymentIntegrationTest.java
├── library/LibraryIntegrationTest.java
├── operation/StatisticsIntegrationTest.java
└── notification/EmailTaskIntegrationTest.java
```

测试类按业务组织，实际拆分依据测试规模。单元测试覆盖业务计算及分支；集成测试覆盖真实 MySQL 约束、锁、事务、查询和 Redis 安全状态；HTTP 接口用 Spring Boot Test、Apifox/Postman；OSS/SMTP 使用隔离测试服务与故障模拟，绝不触及生产数据。前端优先验证 request.ts 与 useCheckout.ts；Vitest 为待 S3 评估的工具而非已锁定依赖。人工浏览器联调覆盖明暗主题、权限、购买全流程、后台和部署。并发测试须用独立事务及连接，不能仅依赖单测试方法整体回滚掩盖真实提交问题。执行测试需记录实际结果与截图。

沿用既有 DB-01～DB-24、T01～T34，不复制另一套功能验收编号。以下为测试责任映射（涉及多模块可交叉执行）：

| 模块 | S1.2 DB 测试 | S1.3 API 测试 |
| --- | --- | --- |
| User | DB-01、17、18、24 | T01–08 |
| Catalog | DB-02–05、12、14、19、22 | T09–17、29、34 |
| Trade | DB-06–15、24 | T18–28、33 |
| Library | DB-09–11、14、15、24 | T05、13、18、24、25、27、28 |
| Operation | DB-16、23 | T25、29、30 |
| Notification | DB-20、21 | T25、31、32 |
| 公共及前端 | DB-18、19、22、24 | T06、07、09、10、21、26、33、34 |

S1.4 特有结构验收：逐一检查 21 对业务 Service 接口与实现、20 个 Controller、14 个表映射、58 个 HTTP 方法路径权限；检查无跨模块 Mapper 注入、无循环 Bean、无错误的事务代理调用；检查全部配置与 SQL 文件能定位。采用代码审查及必要的简单自动检查，不强制新增 ArchUnit 依赖。所有测试为待执行计划，不声明已经通过。

### 8.2 文档及课程交付

`docs/design/` 保留已确认 S0、S1.1 V1.3、S1.2 V1.3、S1.3 V1.0、本文及后续阶段文档；`docs/testing/` 记录测试方案、实际结果及截图；`deployment.md` 记录上线、回滚、备份、校园网可访问性、证书和运维；`ai-usage.md` 记录真实提示词、使用工具、修改内容、验证及人工审查。README 必须写明学号、姓名、代码文件说明、运行方式、项目介绍及部署信息。测试账号口令在课程提交要求允许的受控渠道提供，不提交生产凭证。报告按学校模板整理，覆盖系统设计、关键代码、测试及截图、部署过程、链接、参考资料和 AI 使用总结。提交后至少三个月保证校园网正常访问（ex.html）；实验报告模板给出提交日期 2027-01-13，课程课件同时要求期末考试时提交，最终以教师通知为准。

### 8.3 命名与开发规范

| 对象 | 约定与示例 |
| --- | --- |
| Java 包 | 小写 `com.arcadia.trade.service.impl` |
| Java 类 | PascalCase：PaymentService、PaymentServiceImpl、PaymentMapper |
| Java 方法/变量 | camelCase：createOrder、totalAmount |
| 常量 | UPPER_SNAKE_CASE |
| DTO/VO | 动作或查询 + DTO、响应模型 + VO |
| Entity / Enum | 业务名及状态名：GameEntitlement、OrderStatus |
| Mapper XML | 对应 Mapper 类名及 namespace |
| SQL | snake_case；保持 S1.2 表名、字段、约束及索引 |
| Vue 页面/组件 | PascalCase + View / PascalCase |
| TS 模块 | camelCase；类型 PascalCase；函数 camelCase |
| Composable/Store | useCheckout、useAuthStore |
| CSS | kebab-case，语义变量如 --color-background |
| Git | feat(trade): 实现订单创建；fix(user): 修复注销；refactor / test / docs / chore |

Spring Boot 4.2 使用 jakarta 命名空间；构造器注入；方法命名体现业务而不是仅 CRUD；避免通用 BaseController/BaseService 抹平业务语义。日志脱敏，不记录 JWT、密码及凭证；SQL 参数绑定，禁止拼接未经白名单验证的排序表达式。关键规则、事务、非显然并发逻辑有注释。前端采用 TypeScript 明确类型；不滥用 any，不把路由守卫作为安全边界。

`AGENTS.md` 记录技术栈、基线、目录及依赖边界、构建测试命令、禁止事项、阶段目标；命令在 S3 实际初始化后填写。AI 辅助遵循 vb.html：先读后写、按功能小步实现、运行验证、审查 diff、真实 Git 提交、保留提示词；直接采纳的 AI 生成代码段按课程要求注释标注；本人须能解释核心代码，安全密钥不得输入 AI 或提交仓库，不伪造截图、地址、测试账号。Codex 默认工作区写入，设计阶段只读；禁止完全访问。Git 不强制复杂分支模型，保持主分支稳定，按功能点提交。

## 九、严格审查记录

| 编号 | 草案风险或可精简处 | 正式版处理 |
| --- | --- | --- |
| R01 | 草案默认具体 Service 与用户新决策不符 | 21 对业务接口与实现全量分离，基础设施 Service 同样分离；组件不机械接口化 |
| R02 | ServiceImpl 再套多层抽象，或公开通用 CRUD | 保留三层，接口公开实际能力，不引入 Facade/Repository/DDD |
| R03 | 草案仅用编号范围映射 API，DTO/VO 代表性不足 | 按原接口总表核查 58 个不同方法路径，逐项指定入口与请求模型，保留权限和响应 |
| R04 | GameWrite 同类绑定无法可靠区分 PATCH 字段缺失/null | 创建与更新 DTO 分离，全部 PATCH 明确存在性处理 |
| R05 | DTO 查询参数过度复用，可能放宽权限或筛选契约 | 区分商城/后台游戏查询、个人/后台订单查询、总览/排行查询 |
| R06 | VO 继承导致 Library → Trade 等反向依赖 | Catalog/User/Notification 持有只读投影；WishlistItem 独立定义 |
| R07 | 缓存与商品查询或交易校验混杂 | CatalogCache 技术组件独立；GamePriceService 权威读取，避免新业务 Service 空壳 |
| R08 | 浏览日志遗漏缓存命中，或失败仍算成功 | API-14 入口统一记录；失败返回 503；不将内部查询计入 VIEW |
| R09 | 交易幂等冲突、超时取消被异常回滚 | 明确 TransactionTemplate 边界、回滚后查询、超时提交后返回错误 |
| R10 | 交易服务相互调用实现类或不同事务独立提交 | 接口依赖、同事务写入、明确禁止反向调用和内部 Bean 循环 |
| R11 | OSS 替换/删除只核查本模块引用，可能引入环 | ObjectReferenceMapper 专用只读核查两表；网络调用移出锁事务；未知提交结果先查证 |
| R12 | 邮件领取、发送、状态写入混在事务内 | 领取提交后 SMTP；占用标识条件更新、预算前置、有限重试 |
| R13 | RequestId 只在 MVC，安全异常可能缺少追踪 | 安全链前生成；安全与 MVC 统一错误响应；非 JSON 网关错误前端兼容 |
| R14 | Redis 安全状态与普通缓存混清或故障放行 | 命名隔离、noeviction、持久化、503、完整性不明轮换密钥 |
| R15 | 单 Vue 前端却提前锁定大量页面/组件 | 保留功能映射，S2 决定合并和组件复用；三 Store 按需共享 |
| R16 | SQL 重复、生产初始化脚本破坏旧数据、Docker 构建上下文不明 | 唯一 SQL 来源、非敏感 seed、卷首次初始化、明确挂载或上下文 |
| R17 | 只做单元测试不能验证并发一致性 | 映射原 DB/API 验收、真实 MySQL/Redis、隔离 OSS/SMTP、浏览器端恢复测试 |
| R18 | 教师是否接受数字交付仍列为待确认 | 按用户确认关闭该设计疑问；仍须完成真实功能、测试、部署及报告 |

### 9.1 保留与排除

保留 20 个 Controller：按公开、个人、管理员、独立资源分组，数量不是目标；每组已有明确 API，避免为单一接口机械创建其他 Controller。保留 21 个业务 Service：交易、查询、定价、媒体、邮件发送等职责确有不同事务或协作需求；不为单表强制建立一对 Service，支付流水、订单明细等仍属于交易业务。保留额外只读 Mapper、必要定时任务、JWT 技术组件及 OSS 补偿能力。取消草案中独立 CatalogCacheService 业务接口改为实际技术组件；JWT 技术组件以 Provider/Store 表达签发与撤销数据访问；不额外创建 IJwtProvider 等无实际需求的接口。全量 Service 分离适用于所有实际业务 Service 及 FileStorageService；不以改名规避真实业务服务的分离。

不建多 Maven 模块、Admin 重复模块、全局业务模型、LocalStorage、通用支付网关、独立事件总线、通用调度平台、消息队列、ES、迁移框架或自研 UI 组件库，不提前生成空文件。必要事务操作和只读查询不是过度工程化；若实现阶段发现确需调整，先审查并更新设计。

### 9.2 审查结论及待验证事项

| 项目 | 静态审查结果 |
| --- | --- |
| 后端 | 单 Maven、六模块、20 Controller、21 对业务 Service/Impl，另 1 对 OSS 服务/实现 |
| 数据库 | 14 张业务表与实体、所有权完整对应；无新增表 |
| API | 58 个唯一 HTTP 方法/路径组合；所有接口映射到 Controller 及 Service，未改变请求权限和响应契约 |
| 前端 | 单 Vue 双布局，六 API 模块，三共享 Store；页面候选待 S2 确认 |
| 安全、交易、通知 | 继承上游规范，明确组织与事务边界；运行正确性待测试 |
| 课程 | 教师接受数字交付由用户确认；实际验收仍待完成 |

本阶段为静态设计审查，不执行代码、SQL、并发测试、外部服务测试或部署验证。审查确定的新增组织细节（不是上游既有决策）：单仓库目录命名、21 对业务服务拆分、基础设施只读引用 Mapper、事务模板的使用、超时提交后错误映射、DTO/VO 命名、前端三 Store、测试组织及 SQL 单来源。保持上游文件不变；S1.5 可将教师确认记入综合审查决策清单。S3 尚待确定精确依赖版本、MySQL 排序规则与 CHECK 支持、JWT 库、OSS/SMTP 供应商与配额、限流参数、测试框架、包管理器、云服务器与域名、实际性能及安全验证。S2 确认视觉与页面组合。未新增 API、数据库表或业务功能。

后续进入 S1.5 系统设计综合审查，通过后进入 S2 UI/UX，再进行 S3 工程初始化。

## 十、设计依据

- `Arcadia-S1.1-总体架构设计-V1.3.md`，特别是第四至九章、十一至十二章。
- `Arcadia-S1.2-数据库设计-V1.3.md`，特别是第三、五、七至十一、十三章。
- `Arcadia-S1.3-API接口设计-V1.0(1).md`（正式 V1.0，上传文件名带 (1)），特别是第二至七章、八至十四章。
- `ex.html`（课程实验，尤其第 3、5、6、8 页）；`vb.html`（尤其第 3、5、10–13、18–21 页）；`实验报告模板.docx`。
- S1.4 V0.1 草案与本轮用户确认的两项决策。
