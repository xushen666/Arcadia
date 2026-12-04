# Arcadia · S2.4 交互原型 V1.0

原型沿用 S2.3 的「分界之门」Logo、明暗主题和 25 个页面视图。页面使用静态 HTML、CSS 和 JavaScript。价格、用户、订单、支付、邮件和后台操作均为 Mock 数据与交互。

## 运行

使用 Chrome 或 Edge 打开 index.html。从 Arcadia 根目录也可运行以下命令，再访问 http://127.0.0.1:8765/。

    python -m http.server 8765 --bind 127.0.0.1 --directory docs/prototypes/s2.3

页底演示栏可切换游客、玩家和管理员、跳转页面及切换素材。结算和订单详情提供可手动触发的异常演示。主题可选浅色、深色或跟随系统。

## 完善内容

- 商城和账户：双层导航、精选、搜索筛选与分页、媒体浏览、注册登录与退出、昵称及头像管理、改密后重新登录、愿望单和个人游戏库。
- 模拟交易：购物车按选中项报价，逐款确认价格，保存订单快照，模拟支付和零元领取后授予权益。演示变价、购买冲突、原请求重放、结果查询、取消和过期。
- 管理后台：创建草稿、完善资料和媒体、上架／下架／归档，复用表单和抽屉维护分类、标签、促销与客户。补齐运营统计、日志、订单只读详情以及失败邮件重发。重发按 A01 新开周期，重试次数归零并清空任务错误。
- 可用性：修正浅色错误标签对比度、移动端后台整页溢出，补齐键盘焦点、状态反馈和本地图片。

## 素材来源与获取结果

- assets/real/ 中 5 张封面和 3 张宣传图均下载自 [原始素材清单](references/manifest.json)，解码后转为本地 WebP。清单中 ELDEN RING 和 Red Dead Redemption 2 无单独宣传图，详情使用已有封面或截图。
- 三张额外的游戏截图取自公开 Steam 商品页，已下载并写入详情的截图列表。ELDEN RING 和 Stardew Valley 的截图请求重试后仍超时，继续展示可用的本地封面或宣传图。

| 本地文件 | 原图 |
| --- | --- |
| 1-screenshot.webp | [Black Myth: Wukong · Steam](https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/2358720/ss_86c4b7462bba219a0d0b89931a35812b9f188976.1920x1080.jpg?t=1760601605) |
| 2-screenshot.webp | [Cyberpunk 2077 · Steam](https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1091500/ss_2f649b68d579bf87011487d29bc4ccbfdd97d34f.1920x1080.jpg?t=1794474878) |
| 4-screenshot.webp | [Red Dead Redemption 2 · Steam](https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1174180/ss_66b553f4c209476d3e4ce25fa4714002cc914c4f.1920x1080.jpg?t=1759502961) |

概念占位图和[参考图库](references/index.html)保留。图库保留外站参考截图的原址，当前原型页面使用本地游戏素材。第三方图片与商标用于课程原型展示，权利归各原权利人。

[原型截图](SCREENSHOTS.md) · [实际浏览器验证](browser-checks.txt)
