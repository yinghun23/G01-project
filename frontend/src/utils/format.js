/**
 * 兼容后端两种时间输出：
 * - 工单相关 VO 使用 @JsonFormat："2026-12-01 09:00:00"
 * - 分类/工程师等实体的 LocalDateTime 可能是 ISO："2026-12-01T09:00:00"
 */
function normalize(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').replace(/\.\d+$/, '')
}

export function formatDateTime(value) {
  const text = normalize(value)
  if (!text) return '—'
  const m = text.match(/^(\d{4}-\d{2}-\d{2})[ ](\d{2}:\d{2})/)
  return m ? `${m[1]} ${m[2]}` : text
}

export function formatDateTimeFull(value) {
  const text = normalize(value)
  if (!text) return '—'
  const m = text.match(/^(\d{4}-\d{2}-\d{2})[ ](\d{2}:\d{2}:\d{2})/)
  return m ? `${m[1]} ${m[2]}` : text
}

// 后端比率已经是百分比数值（如 73.33）
export function formatPercent(value) {
  const n = Number(value ?? 0)
  return `${Number.isFinite(n) ? n.toFixed(2) : '0.00'}%`
}

// confidence 是 0-1 小数（如 0.842）
export function formatConfidence(value) {
  const n = Number(value ?? 0)
  return `${(Number.isFinite(n) ? n * 100 : 0).toFixed(1)}%`
}

export function formatMinutes(value) {
  const n = Number(value ?? 0)
  return `${Number.isFinite(n) ? n.toFixed(2) : '0.00'} 分钟`
}

export function formatScore(value) {
  const n = Number(value ?? 0)
  return Number.isFinite(n) ? n.toFixed(2) : '0.00'
}