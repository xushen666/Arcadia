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

S1 系统详细设计于 2026 年 12 月 4 日冻结。S2 完成产品定位、页面规划、视觉规范及覆盖 25 个页面视图的 Mock 交互原型 V1.0。S2.5 综合设计审查和 V01–V03 最终浏览器回归均通过，S2 于 2026 年 12 月 5 日正式关闭。S3 工程初始化及用户批准的技术版本修订已交付，待本地构建、数据库与前后端联调验收。

[交互原型的运行方式和功能清单](docs/prototypes/s2.3/README.md) · [浏览器截图](docs/prototypes/s2.3/SCREENSHOTS.md) · [交互验证记录](docs/prototypes/s2.3/browser-checks.txt)

## 开发运行

S3 已建立 backend、frontend、database 和本地 MySQL/Redis 配置。请按 [S3 工程初始化](docs/design/Arcadia-S3-工程初始化-V1.1.md) 的运行步骤完成首次启动和验收；本地 Vue 5173、Spring Boot 8080、MySQL 3307→3306、Redis 6380→6379；保留原本机 MySQL。不得将开发探针、Swagger 或开发 Compose 作为生产部署。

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
