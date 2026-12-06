# S4.1 认证安全周期与 OSS 延迟清理

本说明落实 S1.5 A04、A06，不改变业务 API、表结构或单 JWT 方案。

## JWT 首次启用与异常恢复

正常重启沿用原签名密钥及完整的 Redis 撤销状态，不创建新周期。服务不会因 Redis PONG、哨兵不存在或指纹不匹配而自行初始化；完整性缺失返回 503，当前进程锁定该密钥的认证。

以下步骤仅适用于首次启用认证，或已确认撤销状态丢失/不确定的恢复。**不要在普通重启时执行，不要复用曾签发 JWT 的密钥，也不要删除或清空 Redis 数据。** 如怀疑部分撤销键丢失，即使哨兵仍存在，也必须暂停认证并轮换。

1. 停止所有 Arcadia 后端实例，禁止在旧密钥仍服务时更改周期。
2. 在本机安全生成至少 32 随机字节的新密钥，以十六进制表示，并安全保存至忽略提交的 .env 或部署密钥管理系统。不要打印、粘贴给 AI 或提交真实密钥。轮换后不得重新使用旧密钥。
3. 在项目根目录 PowerShell 中，确保进程环境变量 ARCADIA_JWT_SECRET 已加载**全新且已持久保存**的密钥，Docker Compose 正确指向独立 Arcadia Redis。以下命令仅计算指纹并写入安全周期，不传输原密钥至 Redis：

```powershell
if ([string]::IsNullOrWhiteSpace($env:ARCADIA_JWT_SECRET) -or [Text.Encoding]::UTF8.GetByteCount($env:ARCADIA_JWT_SECRET) -lt 32) {
    throw "Load a new securely persisted JWT secret first."
}
$sha = [Security.Cryptography.SHA256]::Create()
try {
    $fingerprint = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($env:ARCADIA_JWT_SECRET))).Replace('-', '').ToLowerInvariant()
} finally {
    $sha.Dispose()
}
$marker = $fingerprint + ':' + [guid]::NewGuid().ToString()
docker compose exec -T redis redis-cli -n 0 SET arcadia:auth:integrity:epoch $marker
if ($LASTEXITCODE -ne 0) { throw "Redis epoch initialization failed; keep authentication stopped." }
```

确认输出 OK；若不是 OK，保持后端停止。此命令只修改 Arcadia Redis DB 0 的指定哨兵，不删除其他键。测试环境使用独立 DB 1，不得将测试密钥或测试 Redis 用于开发/生产认证。

4. 确认 Redis AOF/noeviction、数据卷、访问控制和备份符合设计，启动使用新密钥的后端。
5. 验证旧 JWT 不可使用、新登录可用、注销记录生效、普通重启保留撤销状态。记录轮换时间和验证结果（不记录密钥或 JWT）。

哨兵只是检测机制之一，不是撤销记录完整性的数学证明。运维发现数据恢复、异常清理、持久化丢失或其他完整性风险时须主动停止认证，执行上述轮换步骤。

## OSS 旧对象与不确定提交的延迟清理

旧头像、旧媒体及提交结果不确定的上传对象，在无法确认有效访问期结束之前不直接删除。当前实现记录 OSS-DEFERRED-CLEANUP 事件、对象 Key、原因及时间；确定未提交且未暴露的新对象仍可补偿删除。

S5 配置真实 OSS 时，运维应：

- 保存可检索且受权限保护的清理日志，保留期覆盖实际缓存、签名 URL 及清理窗口。
- 确认旧缓存失效及最长 URL 有效期已结束；无法确认则保留对象。
- 删除前再次查询 users 与 game_media 两处权威引用，确保无引用、属于当前隔离前缀；不根据历史日志盲删。
- 记录处理结果和删除失败原因（不记录凭证）。不引入持久化清理任务表或本地上传备用方案。

真实 OSS 替换、删除与引用核验见 [S5.1 阿里云 OSS 集成与验收](s5.1-aliyun-oss.md)。
