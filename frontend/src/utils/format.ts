// AI 辅助生成（S4.1）：展示层精确金额、日期时间格式化及字节数计算（不以浮点数决定业务成交）。
export function formatCurrency(amount: string | null | undefined): string {
  if (amount == null || amount === '') return '—'
  return `¥${amount}`
}

export function formatDisplayPrice(amount: string | null | undefined): string {
  if (amount == null || amount === '') return '—'
  if (amount === '0.00' || amount === '0') return '免费'
  return `¥${amount}`
}

export function moneyToCents(amount: string | null | undefined): bigint {
  if (!amount) return 0n
  const match = /^(\d+)(?:\.(\d{1,2}))?$/.exec(amount.trim())
  if (!match) return 0n
  const yuan = BigInt(match[1] || '0')
  const fracRaw = (match[2] || '').padEnd(2, '0')
  return yuan * 100n + BigInt(fracRaw)
}

export function centsToMoney(cents: bigint): string {
  const negative = cents < 0n
  const abs = negative ? -cents : cents
  const yuan = abs / 100n
  const fen = (abs % 100n).toString().padStart(2, '0')
  return `${negative ? '-' : ''}${yuan.toString()}.${fen}`
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—'
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return iso
  return date.toLocaleString('zh-CN', { hour12: false })
}

export function toUtcIsoOrUndefined(localDateTimeInput: string): string | undefined {
  const trimmed = localDateTimeInput.trim()
  if (!trimmed) return undefined
  const parsed = new Date(trimmed)
  if (Number.isNaN(parsed.getTime())) return undefined
  return parsed.toISOString()
}

export function utf8ByteLength(text: string): number {
  return new TextEncoder().encode(text).length
}
