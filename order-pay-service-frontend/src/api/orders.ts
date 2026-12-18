import http from './http'
import type {
  CheckoutResponse,
  CreateOrderRequest,
  OrderResponse,
  OrderStatus,
  OrderSummaryResponse,
  PageResponse,
  UpdateOrderRequest,
} from '@/types/api'

/** 下单：成功返回 201 和完整订单。总价以返回值为准 */
export async function createOrder(body: CreateOrderRequest): Promise<OrderResponse> {
  const { data } = await http.post<OrderResponse>('/orders', body)
  return data
}

export interface ListOrdersParams {
  /** 不传表示全部状态 */
  status?: OrderStatus
  /** 页码，从 0 开始（和后端一致；页面显示时加 1） */
  page: number
  /** 每页条数，后端上限 100 */
  size: number
}

/** 我的订单列表，最新的在前（排序由后端固定） */
export async function listMyOrders(
  params: ListOrdersParams,
): Promise<PageResponse<OrderSummaryResponse>> {
  const { data } = await http.get<PageResponse<OrderSummaryResponse>>('/orders', { params })
  return data
}

/** 我的订单详情。订单不存在或属于别人时，后端统一返回 404 */
export async function getMyOrder(id: number): Promise<OrderResponse> {
  const { data } = await http.get<OrderResponse>(`/orders/${id}`)
  return data
}

/**
 * 为订单创建支付页（F4）。已有未过期的支付页时，后端返回原来那个（同一个链接）。
 * 订单不是待支付、或上一笔付款还在处理时，后端返回 409
 */
export async function checkout(id: number): Promise<CheckoutResponse> {
  const { data } = await http.post<CheckoutResponse>(`/orders/${id}/checkout`)
  return data
}

/**
 * 修改订单（F5）：整体替换明细和备注，按商品当前价格重新计算，返回新的订单（version 加 1）。
 * 有未完成的支付页时，后端会先让它失效。version 不一致、订单不是待支付时返回 409
 */
export async function updateOrder(id: number, body: UpdateOrderRequest): Promise<OrderResponse> {
  const { data } = await http.put<OrderResponse>(`/orders/${id}`, body)
  return data
}

/** 取消订单（F5）：返回 200 和取消后的订单。已经取消的订单再取消也返回 200（幂等） */
export async function cancelOrder(id: number): Promise<OrderResponse> {
  const { data } = await http.delete<OrderResponse>(`/orders/${id}`)
  return data
}
