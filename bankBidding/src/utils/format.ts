/** 数字 / 时间格式化。所有金额单位都是"万元"的整数，展示时加千分位。 */

export function fmtInt(n: number | null | undefined): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  return String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
}

/** 带符号的增量：+5,000 / -1,200 / 0 */
export function fmtSigned(n: number | null | undefined): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  if (n === 0) return '0'
  return (n > 0 ? '+' : '-') + fmtInt(Math.abs(n))
}

/** 倍数：1.25× */
export function fmtMult(m: number | null | undefined, digits = 2): string {
  if (m === null || m === undefined || Number.isNaN(m)) return '--'
  return m.toFixed(digits) + '×'
}

export function fmtScore(n: number | null | undefined, digits = 2): string {
  if (n === null || n === undefined || Number.isNaN(n)) return '--'
  return n.toFixed(digits)
}

/**
 * 解析后端 ISO8601（形如 2026-11-15T16:06:47+08:00）。
 * 小程序 iOS 端不支持 "2026-11-15 16:06:47" 这种带空格的写法，必须走 ISO。
 */
export function parseDate(iso: string | null | undefined): Date | null {
  if (!iso) return null
  const normalized = iso.replace(' ', 'T')
  const d = new Date(normalized)
  return Number.isNaN(d.getTime()) ? null : d
}

function pad(n: number): string {
  return n < 10 ? '0' + n : String(n)
}

/** 全系统统一时间格式：YYYY-MM-DD HH:mm:ss */
export function fmtDateTime(iso: string | null | undefined): string {
  const d = parseDate(iso)
  if (!d) return '--'
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(
    d.getMinutes()
  )}:${pad(d.getSeconds())}`
}

/** 兼容旧调用：与 fmtDateTime 同格式（YYYY-MM-DD HH:mm:ss） */
export function fmtFullTime(iso: string | null | undefined): string {
  return fmtDateTime(iso)
}

/** 纯日期：YYYY-MM-DD（无时分秒，用于赛季起止日这类只有日期的字段） */
export function fmtDate(iso: string | null | undefined): string {
  if (!iso) return '--'
  const pure = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso.trim())
  if (pure) return `${pure[1]}-${pure[2]}-${pure[3]}`
  const d = parseDate(iso)
  if (!d) return '--'
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 相对当前时间的倒计时文案：2 天 03:12:45 / 03:12:45 / 已截止 */
export function countdownText(deadlineIso: string | null | undefined, now = Date.now()): string {
  const d = parseDate(deadlineIso)
  if (!d) return '--'
  let diff = Math.floor((d.getTime() - now) / 1000)
  if (diff <= 0) return '已截止'
  const days = Math.floor(diff / 86400)
  diff -= days * 86400
  const h = Math.floor(diff / 3600)
  diff -= h * 3600
  const m = Math.floor(diff / 60)
  const s = diff - m * 60
  const hms = `${pad(h)}:${pad(m)}:${pad(s)}`
  return days > 0 ? `${days} 天 ${hms}` : hms
}

/** 倒计时拆成 {d,h,m,s} 便于数字卡片分格展示 */
export function countdownParts(deadlineIso: string | null | undefined, now = Date.now()) {
  const d = parseDate(deadlineIso)
  const total = d ? Math.max(0, Math.floor((d.getTime() - now) / 1000)) : 0
  return {
    days: Math.floor(total / 86400),
    hours: Math.floor((total % 86400) / 3600),
    minutes: Math.floor((total % 3600) / 60),
    seconds: total % 60,
    over: total <= 0,
  }
}

export function pad2(n: number): string {
  return pad(n)
}

/** 档位 tagClass → 现样式类 */
export function tagClassOf(tagClass: string | null | undefined): string {
  switch (tagClass) {
    case 'gray':
    case 'blue':
    case 'deep':
    case 'red':
    case 'green':
      return 'tag-' + tagClass
    default:
      return 'tag-gray'
  }
}

export function metricColor(code: string): string {
  switch (code) {
    case 'dep':
      return '#0094d7'
    case 'loan':
      return '#12a65a'
    case 'wealth':
      return '#036db8'
    default:
      return '#036db8'
  }
}

export function metricIcon(code: string): string {
  switch (code) {
    case 'dep':
      return '存'
    case 'loan':
      return '贷'
    case 'wealth':
      return '财'
    default:
      return '·'
  }
}

export function toast(title: string, icon: 'none' | 'success' | 'error' = 'none', duration = 2000) {
  uni.showToast({ title, icon, duration })
}