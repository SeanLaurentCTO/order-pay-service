/**
 * 金额格式化（F2 / R2）。后端所有金额的单位都是"分"（整数），只在显示时转换。
 *
 * 用 Intl.NumberFormat 而不是手写 (cents / 100).toFixed(2) + '$'：
 * 它按币种自动处理符号和小数位（例如日元没有小数），以后支持其他币种不用改代码。
 */
export function formatMoney(cents: number, currency: string): string {
  // 币种的小数位数：USD 是 2，JPY 是 0
  const digits =
    new Intl.NumberFormat('en-US', { style: 'currency', currency }).resolvedOptions()
      .maximumFractionDigits ?? 2
  return new Intl.NumberFormat('en-US', { style: 'currency', currency }).format(
    cents / 10 ** digits,
  )
}
