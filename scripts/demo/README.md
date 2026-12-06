# S5.3 演示数据运行说明

沿用准备包中 20 款商品、9 个分类、17 个标签、6 个精选、8 项促销、6 名玩家及 30 个订单场景。验收依据和实际结果见 [S5.3 记录](../../docs/testing/s5.3-demo-acceptance.md) 与 [25 视图矩阵](acceptance.md)。

## 日常开发与本地登录

现有演示数据已迁入 `127.0.0.1:3307/arcadia`。使用原 `Arcadia Full Stack` 配置启动，日常启动无需再次运行导入、素材下载或订单夹具。以下隔离导入步骤供原始验收复现使用。[日常启动](../../README.md#启动已迁移的本地商城)

管理员的用户名和密码保存在本机 Git 忽略的 `local/.env` 的 `ARCADIA_DEMO_ADMIN_USERNAME` 和 `ARCADIA_DEMO_ADMIN_PASSWORD`。该文件中的旧隔离环境数据库和 JWT 配置用于保留原始验收环境。IDEA 平时加载仓库根目录 `.env`。玩家 `arcadia_demo_01` 至 `arcadia_demo_06` 的密码仍分别保存在 `local/players.json` 的 `p1` 至 `p6`。

在仓库根目录可按需选择以下一条 PowerShell 命令，将对应测试密码复制到剪贴板。

```powershell
((Select-String -Path scripts/demo/local/.env -Pattern '^ARCADIA_DEMO_ADMIN_PASSWORD=').Line -split '=', 2)[1] | Set-Clipboard
(Get-Content -Raw scripts/demo/local/players.json | ConvertFrom-Json).p1.password | Set-Clipboard
```

## 数据与工作目录

- `catalog.json` 保存商品、模拟价格及商品详情中的素材来源说明。语言及 Windows 配置已对照 Steam 公开商品数据。促销以完整导入首次创建促销的时刻为基准。
- `media-manifest.json` 保存 120 张已导入图片的原始链接、格式、尺寸和 SHA-256。`APPROVED` 记录项目用户确认持有授权并指示上传本清单。更换文件时重新核对来源、发布依据和哈希。
- `business-fixtures.json` 是账号、生命周期商品、订单、愿望单和购物车场景。夹具脚本使用现有 API 产生支付、游戏权益、行为日志和邮件任务。
- `local/` 存放本地媒体缓存、导入日志、状态与随机测试凭证，由 Git 忽略。保留和目标数据库配套的 `import-state.json`、`fixture-state.json` 及本地测试账号信息。

## 启动隔离演示环境

用项目的 `database/schema.sql` 和 `database/seed.sql` 初始化新的演示库，并为其分配单独的 Redis DB。首次启动根据 [认证安全周期](../../docs/testing/auth-recovery.md) 生成独立 JWT 密钥并显式建立 Redis 周期。启动进程的 `ARCADIA_DB_URL` 指向演示库，Redis 使用单独端口或 `SPRING_DATA_REDIS_DATABASE`，沿用现有 OSS 变量，并明确设置 `ARCADIA_MAIL_ENABLED=false`。使用一次性管理员初始化或既有的演示管理员。前端按根 README 启动；默认代理后端 `127.0.0.1:8080`。

本地脚本使用 Python 3.12、requests 和 Pillow。已有依赖可直接复用，或使用仓库忽略目录安装。

```powershell
python -m pip install --target scripts/demo/local/python-deps requests Pillow
$env:PYTHONPATH = (Resolve-Path scripts/demo/local/python-deps).Path
python -X utf8 -m unittest discover -v -s scripts/demo -p 'test_import_catalog.py'
python -X utf8 scripts/demo/import_catalog.py --repo-root .
```

脚本默认仅离线核对。需要重建本地媒体缓存时执行以下命令，默认下载并核验清单中已确认的文件。若要审查待确认的本地候选，可加 `--candidates`。

```powershell
python -X utf8 scripts/demo/fetch_media.py --repo-root .
```

从同一个隔离环境运行以下命令。管理员密码按提示输入，也可临时通过 `ARCADIA_DEMO_ADMIN_USERNAME`、`ARCADIA_DEMO_ADMIN_PASSWORD` 传入进程。

```powershell
python -X utf8 scripts/demo/import_catalog.py --repo-root . --apply --drafts-only
python -X utf8 scripts/demo/import_catalog.py --repo-root . --apply
python -X utf8 scripts/demo/run_fixtures.py --confirm-demo
```

`--drafts-only` 录入元数据和分类，保留草稿。完整导入核验 120 张图片后上传、上架并创建促销。相同环境重跑时复用已有 ID，媒体由导入记录的哈希和对象 URL 共同验证。对于之前导入的草稿，脚本仅在原资料仍与清单一致时补记来源说明。遇到写入结果不明时，按 API 核对状态文件中的待确认操作。夹具脚本以场景给定的请求键及首次确认价创建订单。过期用例自然等待约 30 分钟后，再运行以下检查。原处于待支付状态的演示订单也会按同一调度规则取消，重跑脚本会复用这些订单。

```powershell
python -X utf8 scripts/demo/run_fixtures.py --confirm-demo --check-expired
```

可用 `--lifecycle-only` 或 `--accounts-only` 分别准备独立的生命周期商品和演示玩家。验收时从数据库只读核对订单、权益、支付流水、统计与邮件队列。
