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

/**
 * 把日期（YYYY-MM-DD，按浏览器所在时区）转成当天 0 点的 UTC 时间（F6 / R2）。
 * addDays = 1 表示第二天 0 点：后端的时间区间不包含上限，用它就能包含结束当天的所有订单。
 * 日期不合法时返回 undefined（地址栏可以被随意修改）
 */
export function localDateToUtc(date: string | undefined, addDays = 0): string | undefined {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date ?? '')
  if (!match) return undefined
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])]
  const check = new Date(year, month - 1, day)
  // new Date 会把 2 月 31 日自动变成 3 月 3 日，所以要检查日期有没有变
  if (check.getMonth() !== month - 1 || check.getDate() !== day) return undefined
  return new Date(year, month - 1, day + addDays).toISOString()
}
