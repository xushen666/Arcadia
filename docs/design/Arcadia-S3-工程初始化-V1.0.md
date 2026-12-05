# S3 · Arcadia 工程初始化

> 版本：V1.0（代码交付、待本地运行验收）
> 日期：2026-12-05
> 基线：main 245485f39cf133e471eb3f88a8a2551c13ad75f9；S2.5 V01–V03 已通过。
> 状态：后端、前端、数据库和开发配置已提交独立分支，未合并 main。当前环境不能下载 Maven/npm 依赖或运行 Docker，真实构建、SQL 执行和浏览器联调待本地验收。

## 一、初始化目标和范围

遵循 S1.4、S1.5 及 S2 冻结设计，建立单 Maven 后端、单 Vue 前端、14 张表的初始化 SQL 和本地 MySQL/Redis 基础设施。只建立实际使用的目录与文件，不生成六个模块的空壳类，不实现任何正式业务 API。本阶段开发探针 `GET /api/v1/_dev/health` 只在 dev 且非 prod profile 下注册和开放，不是第 59 个业务 API，正式产品不得使用该探针。

## 二、版本与技术决策

| 范围 | 选型 |
| --- | --- |
| Java / Maven | JDK 17，Maven 3.9.x（本地安装，未提交虚构 wrapper） |
| 后端 | Spring Boot 3.5.16；MyBatis-Plus 3.5.15（boot3 starter 与 jsqlparser）；Spring Security、Jackson、Redis、Mail、Connector/J 等由 Boot BOM 管理 |
| JWT | Spring Security OAuth2 JOSE 依赖；签发、验证、撤销及限流在 User 实现 |
| 前端 | Vue ~3.5.47，Vite ^8.0.0，TypeScript ~5.9.3，Vue Router 4、Pinia 3、Axios 1、Tailwind 4、Element Plus 2、ECharts 6 |
| Node / npm | Node 22.12+（建议 22 LTS）、npm 10.9.2；首次真实 npm install 后提交 package-lock.json，后续使用 npm ci |
| 数据 | MySQL 8.4 LTS、Redis 7.4，Docker Compose 开发容器；具体镜像 patch 以本地拉取结果记录 |
| OSS / SMTP | 配置入口预留；暂不选择供应商或使用真实凭证，实际 SDK、隔离 Bucket、邮箱服务和配额在对应模块落实 |

Spring 官方于 2026-06-25 发布 Spring Boot 3.5.16，说明这是 3.5 系列最后一个开源维护版本。遵守已冻结的 Boot 3 方案，不擅自升级 4；正式上线前必须评估后续安全支持或经用户确认升级。上述前端依赖范围尚未通过真实 npm 解析，不能声称兼容性或 lock 已冻结。

来源：
- https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/
- https://docs.spring.io/spring-boot/3.5/system-requirements.html
- https://github.com/baomidou/mybatis-plus/releases
- https://vite.dev/blog/announcing-vite8
- https://tailwindcss.com/docs/installation/using-vite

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
│   ├── package.json, tsconfig.json, vite.config.ts, index.html
│   ├── public/logo.svg
│   └── src/{api,types,router,stores,layouts,views,components,styles}/
├── database/{schema.sql,seed.sql}
├── deploy/redis.conf
├── docker-compose.yml
├── .env.example
└── docs/
```

后端实现 Result/PageResult、基础异常响应、服务端 requestId 与 no-store、Jackson 严格 JSON 基础、MyBatis-Plus 分页、无会话 SecurityFilterChain。尚未接入真实认证，除开发探针外拒绝所有请求，不生成默认用户。前端仅建立实际可用的商城布局、首页开发探针、404、Axios 请求层、类型与主题 store；保留分界之门 SVG 和已冻结的色板。后台布局、真实路由守卫、auth/cart store、业务页面和 ECharts 业务图表按需在 S4 创建。生产构建不展示开发探针区域。

## 四、数据库与安全边界

DDL 从 S1.2 详细数据字典生成全部 14 张表，19 个外键，保留主键、唯一键、状态检查、订单快照、权限版本与邮件占用约束。金额采用 DECIMAL(12,2)，标识精确比较采用 utf8mb4_0900_bin，默认文本 utf8mb4_0900_ai_ci；用户名和邮箱仍由服务层规范化。时间存储初始采用 UTC DATETIME(6)，连接统一 UTC；Java/DTO 对精度、边界及超过微秒输入的处理在对应业务实现测试，不缩窄已冻结请求格式。跨表约束在事务中落实，不由 DDL 冒充已完成。

seed 只提供非敏感分类数据，无真实用户或密码。管理员后续采用一次性显式本地管理初始化命令，使用外部输入的密码生成 BCrypt 哈希，不增加公网初始化 API，不提交默认管理员。具体代码在 User 模块实现。

本地 Compose 只启动 MySQL/Redis，端口绑定 127.0.0.1，独立持久卷、Redis AOF/noeviction、非空环境密码。Redis 可用性不等于 JWT 撤销完整性；A04 的故障停认证及轮换密钥在 User 和部署阶段验收。SQL 仅首次空数据卷执行，不删除已有卷、不重复执行建表脚本。生产四服务 Compose、Nginx HTTPS、Dockerfile、部署和备份在正式部署阶段建立，不将当前开发配置用于公网。

## 五、本地运行（Windows PowerShell）

在 Arcadia 根目录执行。前置条件：JDK 17、Maven 3.9.x、Node 22.12+、npm、Docker Desktop 与 Compose v2 已安装；若本机已有 MySQL/Redis 占用端口，先确认并改用独立端口，不擅自停止或覆盖现有实例。

### 1. 基础设施

首次运行时复制 `.env.example` 为 `.env`（已有 .env 不覆盖），填写 ARCADIA_MYSQL_ROOT_PASSWORD、ARCADIA_DB_PASSWORD、ARCADIA_REDIS_PASSWORD 三个独立随机密码，例如使用 PowerShell 的 [guid]::NewGuid().ToString('N') 在本地生成。使用不含引号的随机十六进制值便于本地环境加载，不提交真实 .env。

```powershell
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
mvn -f backend/pom.xml test
mvn -f backend/pom.xml spring-boot:run '-Dspring-boot.run.profiles=dev'
```

Spring Boot 不会自动读取项目根目录 .env，故须显式传入进程变量。后端仅监听本机 8080。另开终端运行：

```powershell
curl.exe -i http://127.0.0.1:8080/api/v1/_dev/health
curl.exe -i http://127.0.0.1:8080/api/v1/me/profile
```

健康探针应返回 HTTP 200、SUCCESS、mysql/redis=UP 和服务端 requestId；未实现的受保护业务接口应返回 401 UNAUTHENTICATED，不能放行。依赖真实不可用时探针应为 503 SERVICE_UNAVAILABLE，而不是固定成功。

### 3. 前端

```powershell
cd frontend
node -v
npm -v
npm install
npm run build
npm run dev
```

首次 npm install 生成真实 package-lock.json，验收后提交它；后续使用 npm ci。不使用 --force 或 --legacy-peer-deps 掩盖依赖冲突。打开 http://127.0.0.1:5173/，检查三个连接状态、requestId、深浅/跟随系统主题与刷新持久化。前端使用同源 Vite Proxy，不自行开启宽泛 CORS。

## 六、S3 退出验收

| 检查 | 通过标准 | 当前证据 |
| --- | --- | --- |
| 基础依赖 | 实际 Java/Maven/Node/npm/Docker 版本符合配置，npm lock 生成 | 待本地 |
| SQL 与数据 | 新隔离空库成功初始化 14 表、外键及 CHECK 约束实际存在，基础分类正常 | 14 表/19 外键静态核对通过；运行待验收 |
| Redis | 真实 PONG、AOF/noeviction 配置实际生效 | 配置已编写；运行待验收 |
| 后端 | mvn test 与 package 成功；探针、401、依赖故障 503；prod 不开放探针 | 源码及 MVC 测试已提交；待执行 |
| 前端 | npm install、npm run build 成功；真实 Vite 代理请求、主题切换与持久化 | 源码已提交；待执行 |
| 版本控制 | 依赖锁文件、真实测试记录提交；main 无未审查改动，无密钥入库 | 独立分支；锁及测试结果待本地 |

当前工作环境有 Java 21 与 Node 22.16，但没有 Maven 和 Docker，GitHub/Maven Central/npm Registry DNS 不可解析，未执行实际构建或服务启动。没有生成或伪造依赖锁文件、运行日志、截图或测试通过结果。公开部署前仍需核对安全维护、真实凭证、OSS/SMTP 服务、TLS、素材授权及 S1.5 A02–A08。S3 验收完成后再进入业务开发，建议从 User 模块开始。

