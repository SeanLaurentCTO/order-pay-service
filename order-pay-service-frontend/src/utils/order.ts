import type { OrderStatus } from '@/types/api'

/**
 * 订单状态的显示方式（F3 / R2）。列表、详情、以后的管理端都用这里，保证同一个状态处处一致。
 * type 是 Element Plus 标签的颜色。
 */
const STATUS_DISPLAY: Record<OrderStatus, { label: string; type: 'warning' | 'success' | 'info' }> =
  {
    PENDING: { label: '待支付', type: 'warning' },
    PAID: { label: '已支付', type: 'success' },
    CANCELLED: { label: '已取消', type: 'info' },
  }

export const ORDER_STATUSES = Object.keys(STATUS_DISPLAY) as OrderStatus[]

export function statusLabel(status: OrderStatus): string {
  return STATUS_DISPLAY[status].label
}

export function statusTagType(status: OrderStatus) {
  return STATUS_DISPLAY[status].type
}

/** 地址栏里的 status 是任意字符串，只接受合法的状态值 */
export function parseStatus(value: unknown): OrderStatus | undefined {
  return ORDER_STATUSES.find((s) => s === value)
}
