# Arcadia

Arcadia 是《网络应用架构设计与开发》课程的数字游戏商城项目。它参考 Steam 的销售模式与 Epic Games Store 的视觉风格，面向玩家提供商城与个人游戏库，面向运营人员提供管理后台。

## 规划功能

- 玩家可注册登录、浏览和搜索游戏、查看折扣、收藏愿望单、管理购物车、结算及查询订单。
- 采用模拟支付，支持零元领取。交易完成后发放游戏库权益，并异步发送购买确认邮件。
- 后台管理游戏、媒体、分类标签、促销和客户，查看订单、销售统计与行为日志，并处理失败的邮件任务。

## 已确认技术栈

| 范围 | 技术 |
| --- | --- |
| 架构 | B/S、前后端分离、模块化单体、REST API |
| 后端 | Java 25 LTS、Spring Boot 4.2.0、Spring MVC、Spring Security、MyBatis-Plus、Maven、单 JWT |
| 数据与外部服务 | MySQL 8.4 LTS/InnoDB、Redis 8.2 Extended、OSS、Spring Mail/SMTP |
| 前端 | Vue 3.5、TypeScript 6、Vite 8、Vue Router 5、Pinia 4、Axios、Tailwind CSS、CSS Variables、Element Plus、ECharts |
| 部署 | Linux、Docker Compose、Nginx、同源 HTTPS |

## 当前进度

S1 系统详细设计于 2026 年 12 月 4 日冻结。S2 完成产品定位、页面规划、视觉规范及覆盖 25 个页面视图的 Mock 交互原型 V1.0。S2.5 综合设计审查和 V01–V03 最终浏览器回归均通过，S2 于 2026 年 12 月 5 日正式关闭。S3 工程初始化已通过本地验收并合并。S4 六个模块已通过最终验收并合入 `main`，后端 50 项自动化测试、前端类型检查及生产构建通过，Chromium 已补验 25 个视图的重点交互。[S4.7 关闭审查](docs/testing/s4-unified-acceptance.md) · [S4 测试记录](docs/testing/test-results.md) · [认证首次启用和故障恢复](docs/testing/auth-recovery.md)

[交互原型的运行方式和功能清单](docs/prototypes/s2.3/README.md) · [浏览器截图](docs/prototypes/s2.3/SCREENSHOTS.md) · [交互验证记录](docs/prototypes/s2.3/browser-checks.txt)

## 开发运行

本地 Vue 使用 5173，Spring Boot 使用 8080，Arcadia 的 MySQL 和 Redis 分别映射到 3307 和 6380。前端按锁文件运行 `npm ci`，Swagger 仅在后端 dev profile 下开放。[运行步骤与实际验收记录](docs/design/Arcadia-S3-工程初始化-V1.1.md)

S5.1 在 `s5-integration-deployment` 集成广州阿里云 OSS。将 `.env.example` 中的 OSS 配置加载到 Spring Boot 启动进程，真实 RAM 凭证从本机 `.env` 提供。缺失 OSS 配置时应用仍可启动，图片上传返回 `503 STORAGE_UNAVAILABLE`。SMTP 保持关闭。[Bucket 配置、启动步骤和 S5.1 实测](docs/testing/s5.1-aliyun-oss.md)

S5.2 支持 QQ 邮箱 465 隐式 TLS，用于模拟购买确认。发信默认关闭，真实联调需先核对隔离队列和受控邮箱。后台显示的 `SENT` 表示 SMTP 接受。[SMTP 配置、复现与验收记录](docs/testing/s5.2-smtp.md)

S5.3 已将验收数据迁入日常开发库 `arcadia`。20 款在售游戏、3 款生命周期商品、120 张正式商品图片和 30 笔订单可从原 IDEA 运行配置访问。商品详情注明「素材来源于网络，侵权请告知删除」。[S5.3 验收与迁移记录](docs/testing/s5.3-demo-acceptance.md)

用户已确认跳过 S5.4 全站视觉优化。S5.5 候选发布验收通过。生产 JAR 和静态构建已实跑，OSS 恢复后 120 张原图全部通过 Chromium 复验。[S5.5 验收与生产构建](docs/testing/s5.5-release-acceptance.md)

### 启动已迁移的本地商城

1. 在仓库根目录运行 `docker compose start mysql redis`，启动原有开发容器。MySQL 使用 `127.0.0.1:3307/arcadia`，Redis 使用 `127.0.0.1:6380` 的 DB 0。
2. 在 IntelliJ IDEA 选择原有的 `Arcadia Full Stack`。也可分别运行 `Arcadia Backend` 和 `Arcadia Frontend`。原后端配置使用 `dev` profile，并加载根目录 `.env`。沿用现有 OSS 设置，保持 `ARCADIA_MAIL_ENABLED=false`。
3. 打开 [本地商城](http://localhost:5173)。Spring Boot 使用 8080，Vue 的开发代理沿用原配置。日常启动直接使用迁移后的数据。

演示管理员使用 Git 忽略的 `scripts/demo/local/.env` 中的 `ARCADIA_DEMO_ADMIN_USERNAME` 与 `ARCADIA_DEMO_ADMIN_PASSWORD`。玩家用户名为 `arcadia_demo_01` 至 `arcadia_demo_06`，对应 `scripts/demo/local/players.json` 的 `p1` 至 `p6`。原开发账号也已保留。[本地登录及原始隔离复现说明](scripts/demo/README.md)

首次启动新开发环境时，配置本机 `.env` 后用 `docker compose up -d --wait mysql redis`。MySQL 镜像只在空数据卷导入 SQL，目标由 `MYSQL_DATABASE` 指定。手工执行 SQL 时须连接先创建的空库，S5.3 已迁移的日常数据库只需按上面的步骤启动。[独立测试库初始化与备份恢复](scripts/demo/README.md#空库初始化与备份恢复)

## 正式设计文档

- [S1.1 总体架构设计 V1.3](docs/design/Arcadia-S1.1-总体架构设计-V1.3.md)
- [S1.2 数据库设计 V1.3](docs/design/Arcadia-S1.2-数据库设计-V1.3.md)
- [S1.3 API 接口设计 V1.0](docs/design/Arcadia-S1.3-API接口设计-V1.0.md)
- [S1.4 工程结构设计 V1.1](docs/design/Arcadia-S1.4-工程结构设计-V1.1.md)
- [S1.5 系统设计综合审查 V1.2（最终冻结版，含 A01 邮件重试修订）](docs/design/Arcadia-S1.5-系统设计综合审查-V1.2.md)
- [S2.1 产品定位与视觉风格设计 V1.0](docs/design/Arcadia-S2.1-产品定位与视觉风格设计-V1.0.md)
- [S2.2 信息架构与页面规划 V1.0](docs/design/Arcadia-S2.2-信息架构与页面规划-V1.0.md)
- [S2.3 视觉设计规范 V1.0](docs/design/Arcadia-S2.3-视觉设计规范-V1.0.md)
- [S2.4 页面原型与交互设计 V1.0](docs/design/Arcadia-S2.4-页面原型与交互设计-V1.0.md)

- [S2.5 UI/UX 综合审查 V1.0](docs/design/Arcadia-S2.5-UIUX综合审查-V1.0.md)

- [S3 工程初始化 V1.1](docs/design/Arcadia-S3-工程初始化-V1.1.md)

开发约定见 [AGENTS.md](AGENTS.md)，协作过程见 [AI 使用记录](docs/ai-usage.md)。

## 作者

- 姓名（待填写）
- 学号（待填写）
