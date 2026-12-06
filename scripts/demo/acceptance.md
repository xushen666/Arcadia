# S5.3 验收矩阵

基于 S2.3 references/manifest.json 的 25 个视图。实际操作、结果和截图见 [S5.3 实测记录](../../docs/testing/s5.3-demo-acceptance.md)。

| ID | 页面 | 核心操作与预期 |
|---|---|---|
| P01 | 首页 / | 六款商品配置推荐排序，首页按 API-12 展示前五款，热门、特惠及封面真实加载 |
| P02 | /browse | 20 款在售商品可分页，关键词、分类、标签、价格排序 |
| P03 | /games/:gameId | 封面、宣传图、四张截图、价格、购买状态、浏览日志 |
| P04 | /cart | 加入、删除、选中、批量报价，已购/下架不可买 |
| P05 | /checkout | 逐款报价确认、变价冲突、原价/促销/零元、多商品 |
| P06 | /orders | 订单列表筛选、状态、分页 |
| P07 | /orders/:orderNo | 支付幂等、取消、过期不可支付、历史快照 |
| P08 | /library | 已购权益、免费领取后可见 |
| P09 | /library/:gameId | 已购详情；越权不可见，不额外登记 VIEW |
| P10 | /wishlist | 添加/移除/加入购物车，购买后状态一致 |
| P11 | /profile | 个人资料、改密、头像 JPEG/PNG/WebP、注销旧令牌 |
| P12 | /login | 用户名/邮箱认证、失败反馈、退出 |
| P13 | /register | 注册、重复邮箱/用户名、合法性与限流 |
| A01 | /admin | 总览指标与权威数据库一致 |
| A02 | /admin/games | 四种商品状态及筛选、分页 |
| A03 | /admin/games/new /admin/games/:gameId/edit | 草稿、媒体上传/排序/替换、上架约束 |
| A04 | /admin/taxonomy | 分类/标签、引用约束、缓存刷新 |
| A05 | /admin/promotions | 生效/未来/禁用活动、价格区间、重叠拒绝 |
| A06 | /admin/orders | 按订单、状态、时间查询，只读明细 |
| A07 | /admin/users | 客户列表、禁用/启用、角色隔离 |
| A08 | /admin/reports | 订单金额、销量、日期边界、分类口径与 MySQL 核对 |
| A09 | /admin/activity-logs | 真实 VIEW/PURCHASE 日志；不宣称 VIEW 为 UV |
| A10 | /admin/email-tasks | 任务唯一、内容快照、限流/重试用隔离测试；邮件默认不发送 |
| E01 | /403 | 无权限访问正确反馈 |
| E02 | 未匹配路由 | 404、可返回有效页面 |

## 跨页面/环境
- 实际检查明暗主题、移动端基础适配；只记录视觉问题，S5.4 统一优化。
- 检查每个在售商品所有媒体实际解码：HTTP 200、Content-Type、img.complete、naturalWidth>0；区分 JPEG/PNG/WebP，并保存证据。
- 数据库：20 款在售、三个生命周期测试商品、6 推荐、8 促销、30 笔计划订单（实际结果按业务状态统计）；订单、支付、权益、日志、邮件任务引用一致。禁止伪造历史成交数据。
- SMTP 禁用并核查队列，禁止发送至演示邮箱；S5.2 真发信结论不由模拟测试代替。
- 后端 `mvn -f backend/pom.xml clean verify`；前端 `npm ci`、`npm run typecheck`、`npm run build`；隔离测试环境；补验真实 OSS JPEG/WebP。
- 数据库/OSS 存储引用、错误补偿、A06 清理要求；记录已有风险及 S5.4 待处理事项。
