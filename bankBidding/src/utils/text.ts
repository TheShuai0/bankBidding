/** 中文序号与小工具：轮次文案与后端 NoticeService.cn 保持一致。 */
const CN = ['零', '一', '二', '三', '四', '五', '六', '七', '八', '九']

export function cnNo(no: number | null | undefined): string {
  const n = Number(no || 0)
  if (n <= 0) return String(n)
  if (n < 10) return CN[n]
  if (n === 10) return '十'
  if (n < 20) return '十' + CN[n - 10]
  return String(n)
}

/** 类别文案：A → A 类行 */
export function classText(cls: string | null | undefined): string {
  return cls ? `${cls} 类行` : '未分类'
}

export function escapeHtml(s: string): string {
  return String(s || '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c] as string)
}