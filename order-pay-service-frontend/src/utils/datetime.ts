/**
 * 时间显示（F3 / R2）。
 *
 * 后端返回的是 UTC 时间（例如 2026-12-18T06:51:00.123456Z，末尾的 Z 表示 UTC）。
 * new Date() 能正确解析它，Intl.DateTimeFormat 再按浏览器所在时区显示，
 * 所以北京时间的用户看到的是 14:51，不用自己加 8 小时。
 */
const formatter = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
})

/** 空值（例如还没付款的 paidAt）显示为 — */
export function formatDateTime(value: string | null | undefined): string {
  return value ? formatter.format(new Date(value)) : '—'
}
