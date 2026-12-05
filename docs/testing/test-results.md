# 测试与验收记录

## S4.1 用户中心（2026-12-05）

| 项目 | 命令/方式 | 结果 |
| --- | --- | --- |
| 后端构建与测试 | `mvn -f backend/pom.xml clean verify`（隔离库 `arcadia_test`、Redis DB 1） | 15 项测试通过，BUILD SUCCESS |
| 前端 | `npm ci`、`npm run typecheck`、`npm run build` | 全部通过，0 漏洞 |
| 真实服务接口回归 | 经 Vite 代理 `5173/api/v1` 用 curl 访问真实 Spring Boot、MySQL、Redis | 见下 |

接口回归实际结果：

- 注册 201；重复用户名 409 `USERNAME_EXISTS`；Origin 为 127.0.0.1、localhost 或外部来源均无 403。
- 同一账户连续 5 次错误登录返回 401，第 6 次及之后 429；用户名与邮箱登录的失败计数分开。
- 个人资料查询、昵称修改成功；玩家访问 `/admin/users` 返回 403 `ACCESS_DENIED`；管理员访问 `/me/profile` 返回 200。
- 改密成功后旧 JWT 返回 401，新密码登录成功；注销 200，注销后原令牌 401。
- 管理员客户列表、详情、禁用均成功；被禁用客户登录返回统一凭证错误 401（符合 S1.3 API-02），重新启用后可恢复。
- 未配置 OSS 时头像上传返回 503 `STORAGE_UNAVAILABLE`，不影响其他功能。

未完成或有差异：

- 浏览器页面级验收（登录跳转、个人中心、客户管理抽屉、迟到 401 不清除新登录状态）：浏览器子代理配额耗尽，未执行，待补测。
- 联调中曾见一次非 JSON 的 HTTP 403（注册和第 4 次登录），修复后端 Mapper 装配后用接口回归无法复现，根因未确认，补测时留意。
- 真实 OSS 头像上传属 S5 验收，当前只验证了未配置时的 503 和测试替身。

## S4.1 独立审查修订（2026-12-05）

基于 PR #4 的初版验收记录进行静态审查。已修改 R01 撤销安全周期启动和恢复、R02 原子并发准入、R03 OSS 延迟清理、R04 身份恢复及旧请求隔离、R05 进度描述。增加真实 Redis 测试代码，扩展撤销键丢失 + 组件重建和头像清理测试断言。新增认证与清理运维说明。

| 检查 | 当前结果 |
| --- | --- |
| 组合故障：已撤销 JWT、撤销键/哨兵丢失、组件重建、密钥轮换 | 测试代码已补充，待实际执行（组件重建不是完整进程重启） |
| 并发 12 次账户准入、成功不释放其他在途额度 | 测试代码已补充，待实际执行 |
| OSS 旧对象保留、头像引用清除 | 测试断言已更新，待执行；真实服务仍延期 S5 |
| 503/网络故障身份恢复、迟到旧请求、退出、改密 | 实现已修订，浏览器验收待执行 |
| R06 非 JSON HTTP 403 | 尚未复现或定位；待真实浏览器、网络响应和服务端日志关联核查 |

本次执行环境缺 Maven、Docker、JDK 25，无法连接 GitHub git 域名及依赖下载；通过 GitHub 接口提交源码及静态核对，不声称本轮构建、测试或浏览器验收通过。上一节是初版代码的历史实际运行记录，不作为修订后版本的通过证据。补测完成前 PR #4 仍为草稿，不合并 main。


## S4.2 游戏目录源码交付（2026-12-05，GPT Chat）

基线：s4.1-user 的 af4308c，S4.1 审查修订仍待本地复测；本次按用户请求在独立堆叠分支实现 Catalog，不合并 main，不代表前置阶段已验收。

### 已提交源码与静态核对

- 7 个 Catalog Controller 共 22 个 HTTP 映射，逐一对应 S1.3 API-12～33；六对业务 Service/实现，GamePriceService 统一定价、GameQueryMapper 参数化 SQL，MapperScan 增加 catalog/operation。
- 公共首页、浏览、详情及后台商品列表、创建/编辑、分类标签、促销页面已接入真实 API；媒体上传、替换、排序及删除集成在商品编辑页。购物车、立即购买、愿望单按钮保持禁用，后续 Trade/Library 再接入；不生成模拟成交或假商品。
- VIEW 最小 Operation 登记：公开详情每次成功业务请求登记，缓存命中也登记；其他目录查询不登记。公开缓存使用 Redis 既有 Key，限制在首页 2 分钟/详情 5 分钟及下一促销切换之间，修改提交后失效。
- 提交后从 GitHub 回读 7 个 Controller 的 22 条映射，路由已替换 Catalog 占位；数据库 SQL、冻结 S1/S2 文档、原型、POM、package.json/lock、Compose 与 S4.1 基线一致。
- 无新增表、业务 API、依赖或外部供应商。GameTermMapper 直接维护联合主键关系，无无用实体；multipart 直接绑定必要字段，不增加只为包装参数的 DTO。价格/名称升序，销量降序，发行日期和更新日期降序；使用稳定 ID 次级排序。公开 URL 缺失时只展示占位，不制造假地址。

### 新增测试（尚未执行）

| 测试 | 内容 | 状态 |
| --- | --- | --- |
| GamePriceServiceTest | 精确金额、折扣向下取整、零元、非在售价格 | 待执行 |
| CatalogIntegrationTest.catalogueLifecycleFiltersMediaAndViewLogs | 商品草稿/上架/下架/归档；PATCH null/非法字段；分类 OR/标签 AND、价格筛选、分页、权限；媒体排序/替换/删除；缓存命中 VIEW、缓存失效 | 待执行 |
| CatalogIntegrationTest.promotionsUseHalfOpenIntervalsAndSerializeConcurrentWrites | 独立线程/真实事务并发启用重叠促销；首尾相接、起止边界、调低原价冲突及停用 | 待执行 |

集成测试仅连接明确隔离的 arcadia_test 与非 DB 0 Redis，清理自身创建的目录记录与测试缓存，不清空整库。管理员身份由 Spring Security 测试上下文注入，OSS 使用测试替身；不能作为真实 JWT/OSS 或浏览器验收证据。

### 运行验收与未完成事项

当前执行环境实测 Java 21.0.12.1、Node 22.16.0，无 Maven、Docker、MySQL、Redis；repo.maven.apache.org、registry.npmjs.org 与 github.com 的 DNS 查询未成功。无法在这里完成 Java25/Maven、npm 安装/构建、真实 SQL/Redis、浏览器联调。未伪造运行结果。需要在本机完成：

1. 先完成 S4.1 独立审查后的回归、认证安全周期初始化和 R06 非 JSON 403 复测。
2. 从 s4.2-catalog 同步源码，按 AGENTS 执行 mvn -f backend/pom.xml clean verify；测试库 arcadia_test 应已按冻结 SQL 建好，使用独立 Redis DB 1；不覆盖既有数据库。
3. frontend 下 npm ci、npm run typecheck、npm run build，运行真实服务并浏览器对照 S2 原型验收 P01–P03、A02–A05（创建/编辑共享视图），明暗主题、移动布局、错误及空态。
4. 补测 DB-02～04 及 S1.2 与本阶段有关的 DB 场景、T10～17、促销时间精度、缓存与并发失效、Redis 展示回源、真实 JWT 可选认证 VIEW 关联。新增测试并非完整覆盖；尤其要检查分页 SQL 解析与 projection 查询次数、上传替身失败/并发补偿、真实页面行为。
5. 真实 OSS 上传/读取/替换/删除、访问权限、有效 URL/缓存期、清理日志持久化及安全补偿仍按确认留 S5。当前无凭证时返回 STORAGE_UNAVAILABLE，未确认配置的 URL 不应冒充真实图片。

S4.2 当前仅源码交付、待运行验收。PR 以 s4.1-user 为 base、保持 draft，不开始 S4.3，不自动合并。

## S4.3 游戏收藏源码交付（GPT Chat）

基线 05f4fbf，API-47～51、权益/收藏查询及支付事务内部接口、游戏库/详情/愿望单页面已实现。仍待运行验收：权益归属、下架归档可见、非持有者 404、无 VIEW、分类 OR、价格排序空值末尾、重复收藏、删除幂等、账户切换及并发购买后收藏清理。S4.4 才接入批量状态和购物车。没有真实构建、测试或浏览器验收结果。
