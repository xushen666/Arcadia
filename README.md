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

S1 系统详细设计于 2026 年 12 月 4 日冻结。S2 完成产品定位、页面规划、视觉规范及覆盖 25 个页面视图的 Mock 交互原型 V1.0。S2.5 综合设计审查和 V01–V03 最终浏览器回归均通过，S2 于 2026 年 12 月 5 日正式关闭。S3 工程初始化已通过本地验收，后端测试与构建、前端锁文件与构建、隔离 MySQL/Redis 和浏览器联调均已验证。S3 已合并，S4 业务开发按阶段推进：S4.1 用户中心（API-01～11、登录注册、个人中心、后台客户管理）已交付，初版构建与接口测试有通过记录；独立审查修订后的构建、回归及浏览器验收待执行，真实 OSS 头像验收延至 S5。S4.2 游戏目录（API-12～33、商城首页/浏览/详情、后台商品编辑/分类/促销/媒体）已提交源码及测试代码，依赖 S4.1 最新审查分支，实际构建、数据库与浏览器验收待执行；真实 OSS 验收延至 S5。S4.3 游戏收藏（API-47～51）源码已交付，真实构建与联调待验收；S4.4 交易中心（API-34～46）源码及测试代码已提交，真实构建、支付事务与前端恢复验收待执行；S4.5 通知中心（API-56～58）源码及邮件状态机测试代码已交付，真实 SMTP 默认关闭、待 S5 配置；S4.6 运营管理（API-52～55）源码、ECharts 页面及统计测试代码已交付。S4 六个模块源码均已提交，全部阶段统一真实验收及独立审查尚未完成，见 [S4 统一验收清单](docs/testing/s4-unified-acceptance.md)；暂不合并 main。认证首次启用或故障恢复请先阅读 [安全周期初始化与恢复](docs/testing/auth-recovery.md)。详见 [S4 测试记录](docs/testing/test-results.md)。

[交互原型的运行方式和功能清单](docs/prototypes/s2.3/README.md) · [浏览器截图](docs/prototypes/s2.3/SCREENSHOTS.md) · [交互验证记录](docs/prototypes/s2.3/browser-checks.txt)

## 开发运行

本地 Vue 使用 5173，Spring Boot 使用 8080，Arcadia 的 MySQL 和 Redis 分别映射到 3307 和 6380。前端按锁文件运行 `npm ci`，Swagger 仅在后端 dev profile 下开放。[运行步骤与实际验收记录](docs/design/Arcadia-S3-工程初始化-V1.1.md)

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
