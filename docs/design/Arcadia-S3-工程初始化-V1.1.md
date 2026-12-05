# S3 · Arcadia 工程初始化

> 版本：V1.1（用户确认技术升级及本地运行验收）
> 日期：2026-12-05
> 基线：main 245485f39cf133e471eb3f88a8a2551c13ad75f9；S2.5 V01–V03 已通过。
> 状态：S3 本地运行验收通过，记录提交在 `s3-initialization` 和 PR #3。验收起点为 `0b35773`，S4 待启动。

## 一、初始化目标和范围

遵循 S1.4、S1.5 及 S2 冻结设计，建立单 Maven 后端、单 Vue 前端、14 张表的初始化 SQL 和本地 MySQL/Redis 基础设施。只建立实际使用的目录与文件，不生成六个模块的空壳类，不实现任何正式业务 API。本阶段开发探针 `GET /api/v1/_dev/health` 只在 dev 且非 prod profile 下注册和开放，不是第 59 个业务 API，正式产品不得使用该探针。

## 二、版本与技术决策

| 范围 | 选型 |
| --- | --- |
| Java / Maven | Java 25 LTS，已核对用户 Temurin 25.0.5.1 / Maven 3.10.2；编译及部署目标均为 Java 25 |
| 后端 | Spring Boot 4.2.0；MyBatis-Plus 3.5.18.1（boot4 starter 与 jsqlparser）；Jackson 3；Springdoc 3.2.1；Spring Framework、Security、Redis、Mail、Connector/J 等由 Boot BOM 管理 |
| JWT | Spring Security OAuth2 JOSE 依赖；签发、验证、撤销及限流在 User 实现 |
| 前端 | Vue ~3.5.47，Vite ^8.4.1，TypeScript ~6.0.3，Vue Router ^5.6.1，Pinia ^4.1.0，@vue/devtools-api ^8.2.1，Axios ^1.22.0，Tailwind 4、Element Plus 2、ECharts ^6.1.0，vue-tsc ~3.3.12；实际补丁由 npm lock 锁定 |
| Node / npm | Node 24 LTS（用户 24.14.0）、npm 11.12.1；首次真实 npm install 后提交 package-lock.json，后续使用 npm ci |
| 数据 | MySQL 8.4.13.1 LTS、Redis 8.2.12 Extended 官方镜像，Docker Engine 29.10.1 / Compose 5.8.1；实际镜像版本与 digest 在本地验收记录 |
| OSS / SMTP | 配置入口预留；暂不选择供应商或使用真实凭证，实际 SDK、隔离 Bucket、邮箱服务和配额在对应模块落实 |

2026-12-05 用户确认从 Boot 3.5 升级到 Boot 4.2、Java 25 LTS 以及上述前端和基础设施升级。实际解析、构建与运行结果见第六节，前端解析版本由锁文件固定。生产端保持默认拒绝，Swagger/OpenAPI 只在开发环境开放。Redis 8.2 Extended 维护至 2030-09-01。Redis 8.x 使用官方提供的许可选项，公开部署及再分发前确认适用许可。

来源：
- https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes
- https://docs.spring.io/spring-boot/reference/using/build-systems.html
- https://docs.spring.io/spring-boot/how-to/spring-mvc.html
- https://github.com/baomidou/mybatis-plus/releases
- https://github.com/springdoc/springdoc-openapi/releases
- https://github.com/vuejs/pinia/releases
- https://github.com/vuejs/language-tools/releases
- https://vite.dev/blog/announcing-vite8
- https://redis.io/docs/latest/operate/oss_and_stack/install/version-mgmt/
- https://hub.docker.com/_/mysql
- https://hub.docker.com/_/redis


## 三、实际工程组织

```text
Arcadia/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/arcadia/
│       │   ├── ArcadiaApplication.java
│       │   ├── common/{result,exception,web}/
│       │   ├── config/
│       │   └── infrastructure/DevHealthController.java
│       ├── main/resources/application*.yml
│       └── test/java/com/arcadia/infrastructure/
├── frontend/
│   ├── package.json, package-lock.json, tsconfig.json, vite.config.ts, index.html
│   ├── public/logo.svg
│   └── src/{api,types,router,stores,layouts,views,components,styles}/
├── database/{schema.sql,seed.sql}
├── deploy/redis.conf
├── docker-compose.yml
├── .env.example
└── docs/
```

后端实现 Result/PageResult、基础异常响应、服务端 requestId 与 no-store、Jackson 3 严格 JSON 基础、MyBatis-Plus 分页、无会话 SecurityFilterChain。尚未接入真实认证，除 dev profile 的开发探针和本地 OpenAPI/Swagger 文档外拒绝所有请求，不生成默认用户。前端仅建立实际可用的商城布局、首页开发探针、404、Axios 请求层、类型与主题 store；保留分界之门 SVG 和已冻结的色板。后台布局、真实路由守卫、auth/cart store、业务页面和 ECharts 业务图表按需在 S4 创建。生产构建不展示开发探针区域。

## 四、数据库与安全边界

DDL 从 S1.2 详细数据字典生成全部 14 张表，19 个外键，保留主键、唯一键、状态检查、订单快照、权限版本与邮件占用约束。金额采用 DECIMAL(12,2)，标识精确比较采用 utf8mb4_0900_bin，默认文本 utf8mb4_0900_ai_ci；用户名和邮箱仍由服务层规范化。时间存储初始采用 UTC DATETIME(6)，连接统一 UTC；Java/DTO 对精度、边界及超过微秒输入的处理在对应业务实现测试，不缩窄已冻结请求格式。跨表约束在事务中落实，不由 DDL 冒充已完成。

seed 只提供非敏感分类和标签数据。脚本显式将导入会话设为 `utf8mb4`，确保首次初始化正确存储中文。管理员后续采用一次性本地管理初始化命令，使用外部输入的密码生成 BCrypt 哈希，具体代码在 User 模块实现。

本地 Compose 只启动 MySQL/Redis，绑定 127.0.0.1:3307→3306、127.0.0.1:6380→6379，保留原 Windows 服务和 TravelMate 容器，独立持久卷、Redis AOF/noeviction、非空环境密码。Redis 可用性不等于 JWT 撤销完整性；A04 的故障停认证及轮换密钥在 User 和部署阶段验收。SQL 仅首次空数据卷执行，不删除已有卷、不重复执行建表脚本。生产四服务 Compose、Nginx HTTPS、Dockerfile、部署和备份在正式部署阶段建立，不将当前开发配置用于公网。

## 五、本地运行（Windows PowerShell）

在 Arcadia 根目录执行。前置条件：JDK 25、Maven 3.10.2、Node 24 LTS、npm 11.12.1、Docker Desktop 与 Compose 5.8.1 已安装并启动。先核查 3307/6380/8080/5173 无其他监听，不擅自停止或覆盖现有实例。

### 1. 基础设施

首次运行时复制 `.env.example` 为 `.env`（已有 .env 不覆盖），填写 ARCADIA_MYSQL_ROOT_PASSWORD、ARCADIA_DB_PASSWORD、ARCADIA_REDIS_PASSWORD 三个独立随机密码，例如使用 PowerShell 的 [guid]::NewGuid().ToString('N') 在本地生成。使用不含引号的随机十六进制值便于本地环境加载，不提交真实 .env。

```powershell
Get-NetTCPConnection -State Listen | Where-Object { $_.LocalPort -in @(3307,6380,8080,5173) }
docker compose pull mysql redis
docker compose up -d --wait mysql redis
docker compose ps
docker compose exec mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" -D arcadia -e "SHOW TABLES; SELECT @@session.time_zone;"'
docker compose exec redis redis-cli ping
```

检查 14 张业务表、UTC 会话和 PONG。若原数据卷已存在，先核查实际库，勿使用 down -v 或删除卷解决初始化问题。

### 2. 后端

```powershell
# 仅加载本阶段需要的两个密码，不打印真实值。
Get-Content .env | ForEach-Object {
    if ($_ -match '^(ARCADIA_DB_PASSWORD|ARCADIA_REDIS_PASSWORD)=(.+)$') {
        [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
    }
}
java -version
mvn -v
mvn -f backend/pom.xml clean verify
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=dev'
```

Spring Boot 不会自动读取项目根目录 .env，故须显式传入进程变量。dev 后端仅监听本机 8080，连接 3307/6380（若旧进程环境变量设置了 3306/6379，先清除或修订对应 ARCADIA_DB_URL/ARCADIA_REDIS_PORT）。开发 Swagger UI 地址 http://127.0.0.1:8080/swagger-ui/index.html；prod 必须禁止 Swagger 与开发探针访问。另开终端运行：

```powershell
curl.exe -i http://127.0.0.1:8080/api/v1/_dev/health
curl.exe -i http://127.0.0.1:8080/api/v1/me/profile
curl.exe -i http://127.0.0.1:8080/v3/api-docs
```

健康探针应返回 HTTP 200、SUCCESS、mysql/redis=UP 和服务端 requestId；未实现的受保护业务接口应返回 401 UNAUTHENTICATED，不能放行。依赖真实不可用时探针应为 503 SERVICE_UNAVAILABLE，而不是固定成功。

### 3. 前端

```powershell
cd frontend
node -v
npm -v
npm ci
npm run typecheck
npm run build
npm run dev
```

`frontend/package-lock.json` 已由 npm 11.12.1 实际安装生成，使用 `npm ci` 按锁文件安装。打开 http://127.0.0.1:5173/，检查三个连接状态、requestId、深浅及跟随系统主题与刷新持久化。前端通过同源 Vite Proxy 连接后端。

## 六、S3 退出验收

| 检查 | 通过标准 | 当前证据 |
| --- | --- | --- |
| 基础依赖 | 实际 Java/Maven/Node/npm/Docker 版本符合配置，npm lock 生成 | Windows 11 + WSL 2 实测 Temurin 25.0.5.1、Maven 3.10.2、Node 24.14.0、npm 11.12.1、Docker Engine 29.10.1、Compose 5.8.1。`npm ci` 重装后锁文件哈希一致。 |
| SQL 与数据 | 新隔离空库成功初始化 14 表、外键及 CHECK 约束实际存在，基础分类正常 | MySQL 服务器 8.4.13，UTC `+00:00`。14 张 InnoDB 表、14 个主键、19 个外键、16 个唯一约束、12 个 CHECK。非法插入实测分别被外键、唯一键与 CHECK 拒绝。8 条种子为 5 个分类和 3 个标签，用户表为空。 |
| Redis | 真实 PONG、AOF/noeviction 配置实际生效 | Redis 8.2.12 认证后返回 PONG，未认证返回 NOAUTH。AOF 启用，`appendfsync=everysec`、`maxmemory-policy=noeviction` 生效。`WAITAOF` 确认带过期时间的测试写入已完成本地 fsync。 |
| 后端 | 构建与测试、开发探针、统一响应、严格 JSON、Swagger 环境边界 | `clean verify` 构建可执行 JAR，最新测试复测 5/5 通过。开发探针 HTTP 200，MySQL 与 Redis 均为 `UP`。受保护接口返回 401，隔离的 Redis 连接故障返回 503。开发 Swagger UI 和 OpenAPI 可用，生产 Swagger、OpenAPI 与开发探针均返回 401。 |
| 前端 | 安装、类型检查及构建、真实 Vite 代理、主题切换与持久化 | `npm install`、`npm ci`、`npm run typecheck` 和 `npm run build` 均通过。Chromium / Playwright 经 Vite 代理实测三个组件均为 `UP`，明暗偏好刷新后保持，跟随系统随系统设置变化。 |
| 版本控制 | 独立分支、实际锁文件与验收证据、凭证隔离 | `frontend/package-lock.json` 和本记录提交至 `s3-initialization`，更新 PR #3。随机本地密码留在 Git 忽略的 `.env`。 |

验收前确认 3307、6380、8080、5173 空闲。MySQL 和 Redis 使用独立 Arcadia 容器及持久卷。镜像 `mysql:8.4.13.1` 的仓库摘要为 `sha256:dda33f32f0a2dce4cdbf3ffc3ea4db2a99d8f3fa4f22ad41986995f5b9fa46e5`，`redis:8.2.12` 为 `sha256:b5f8ef9acac81e0c2fde20f83f69e9c7dc6491f9a8e21c1f7e2cad20605edfa3`。

### 验收修复与证据

- MySQL 首次导入时客户端默认以 `latin1` 读取中文，实际种子记录出现乱码。`database/seed.sql` 增加 `SET NAMES utf8mb4`。在同一隔离库内用临时表复现并复测，8 条记录的 UTF-8 字节和排序均与源文件一致。仅对本次新建 Arcadia 库中匹配原错误字节的 8 条记录执行了事务更正。
- Jackson Databind 3.1.8 的数字枚举开关已移到 `EnumFeature`。按实际 API 迁移配置，回归测试验证合法枚举名可读、数字枚举被拒绝。实际 Spring MVC 测试上下文也验证未知字段、重复键、字符串到整数以及浮点数到整数均被拒绝。JAR 的应用 class-file 主版本为 69（Java 25），实际加载 Spring Boot 4.2.0、MyBatis-Plus 3.5.18.1 和 Springdoc 3.2.1。
- 真实 HTTP 响应验证了 `code`、`message`、`data`、`requestId` 四字段及 `Cache-Control: no-store`。服务端覆盖客户端传入的 requestId，响应头和正文一致，重复请求获得新 ID。浏览器实际渲染三个 `UP` 状态和匹配的 requestId，并成功加载开发 Swagger 中的探针定义。
- 本次验收复用了本机已安装工具。Maven 使用独立缓存和临时 Central 设置完成构建，绕开验收环境中不可达的本机镜像，系统配置保持原样。前端锁定 Vue 3.5.47、TypeScript 6.0.3、Vite 8.4.1、Vue Router 5.6.1、Pinia 4.1.0；其余精确版本见锁文件。

**结论：S3 工程初始化本地验收通过。S4 业务开发待启动。**

