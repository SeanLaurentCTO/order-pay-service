import http from './http'
import type {
  AdminOrderDetailResponse,
  AdminOrderSummaryResponse,
  AdminUserDetailResponse,
  OrderStatus,
  PageResponse,
  UserResponse,
} from '@/types/api'

/** 管理员查询条件，除分页外都可选。普通用户调用会得到 403 */
export interface SearchOrdersParams {
  status?: OrderStatus
  userId?: number
  /** 精确匹配，要输入完整的订单号 */
  orderNo?: string
  /** 下单时间下限（包含），UTC 的 ISO 格式 */
  from?: string
  /** 下单时间上限（不包含），UTC 的 ISO 格式 */
  to?: string
  /** 页码，从 0 开始 */
  page: number
  /** 每页条数，后端上限 100 */
  size: number
}

/** 查询所有用户的订单。值为 undefined 的条件，axios 不会放进网址 */
export async function searchOrders(
  params: SearchOrdersParams,
): Promise<PageResponse<AdminOrderSummaryResponse>> {
  const { data } = await http.get<PageResponse<AdminOrderSummaryResponse>>('/admin/orders', {
    params,
  })
  return data
}

/** 任意订单的详情，包含全部支付记录 */
export async function getAdminOrder(id: number): Promise<AdminOrderDetailResponse> {
  const { data } = await http.get<AdminOrderDetailResponse>(`/admin/orders/${id}`)
  return data
}

/** 所有用户，按 id 升序。email 可选，按邮箱片段筛选 */
export async function searchUsers(params: {
  email?: string
  page: number
  size: number
}): Promise<PageResponse<UserResponse>> {
  const { data } = await http.get<PageResponse<UserResponse>>('/admin/users', { params })
  return data
}

/** 用户详情和订单统计。用户不存在时 404 */
export async function getAdminUser(id: number): Promise<AdminUserDetailResponse> {
  const { data } = await http.get<AdminUserDetailResponse>(`/admin/users/${id}`)
  return data
}
