import http from './http'
import type { CreateOrderRequest, OrderResponse } from '@/types/api'

/** 下单：成功返回 201 和完整订单。总价以返回值为准 */
export async function createOrder(body: CreateOrderRequest): Promise<OrderResponse> {
  const { data } = await http.post<OrderResponse>('/orders', body)
  return data
}
