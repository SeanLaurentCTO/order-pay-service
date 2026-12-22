/**
 * 后端接口的数据类型，和后端的 request / response 类一一对应。
 * 后端字段有变化时，这里要同步修改。
 */

/** POST /api/auth/login 的返回值（后端 TokenResponse） */
export interface TokenResponse {
  accessToken: string
  tokenType: string
  /** 有效期，单位：秒 */
  expiresIn: number
}

export type Role = 'USER' | 'ADMIN'

/** GET /api/users/me、POST /api/auth/register 的返回值（后端 UserResponse） */
export interface UserResponse {
  id: number
  email: string
  role: Role
  createdAt: string
}

/** 登录和注册的请求体 */
export interface Credentials {
  email: string
  password: string
}

/**
 * 后端所有错误的统一格式（RFC 9457 ProblemDetail，由 GlobalExceptionHandler 生成）。
 * 校验失败（400）时，errors 里会列出每个出错的字段。
 */
export interface ProblemDetail {
  type?: string
  title?: string
  status: number
  detail?: string
  instance?: string
  errors?: { field: string; message: string }[]
}

// ---------- F2：商品与下单 ----------

/** PLAN：套餐档位；ADDON：附加服务，不进档位对比表 */
export type ProductKind = 'PLAN' | 'ADDON'

/** GET /api/products 的一项（后端 ProductResponse） */
export interface ProductResponse {
  id: number
  name: string
  /** 单价，单位：分。例如 1900 表示 19.00 */
  price: number
  currency: string
  kind: ProductKind
  /** 档位 1–3，档位样式只跟着它走；附加服务为 null */
  tier: number | null
  /** 一句话定位 */
  tagline: string
  /** 用量说明，例如"每天约 300 次对话"；附加服务可能为 null */
  quotaText: string | null
  /** 功能清单，按显示顺序排列 */
  features: string[]
}

/** 下单请求里的一行：只有商品 id 和数量，没有价格（价格只由后端决定） */
export interface OrderItemRequest {
  productId: number
  quantity: number
}

/** POST /api/orders 的请求体（后端 CreateOrderRequest） */
export interface CreateOrderRequest {
  items: OrderItemRequest[]
  note?: string
}

export type OrderStatus = 'PENDING' | 'PAID' | 'CANCELLED'

/** 订单明细（后端 OrderItemResponse），名称和单价是下单时的快照 */
export interface OrderItemResponse {
  productId: number
  productName: string
  unitPrice: number
  quantity: number
  lineAmount: number
}

/** 订单（后端 OrderResponse） */
export interface OrderResponse {
  id: number
  orderNo: string
  status: OrderStatus
  /** 总价，单位：分，由后端按数据库价格计算 */
  totalAmount: number
  currency: string
  note: string | null
  items: OrderItemResponse[]
  createdAt: string
  paidAt: string | null
  /** 乐观锁版本号，修改订单时要带回去（F5） */
  version: number
}

// ---------- F3：我的订单 ----------

/** 后端统一的分页结构（PageResponse）。page 从 0 开始 */
export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

/** 订单列表的一项（后端 OrderSummaryResponse）：比 OrderResponse 少了明细和备注 */
export interface OrderSummaryResponse {
  id: number
  orderNo: string
  status: OrderStatus
  totalAmount: number
  currency: string
  createdAt: string
  paidAt: string | null
}

// ---------- F4：支付 ----------

/** POST /api/orders/{id}/checkout 的返回值（后端 CheckoutResponse） */
export interface CheckoutResponse {
  paymentId: number
  /** Stripe 托管的支付页地址 */
  checkoutUrl: string
  /** 支付页的过期时间（UTC） */
  expiresAt: string
}

// ---------- F5：修改和取消 ----------

/** PUT /api/orders/{id} 的请求体（后端 UpdateOrderRequest）：整体替换明细和备注 */
export interface UpdateOrderRequest {
  items: OrderItemRequest[]
  note?: string
  /** 打开编辑时读到的订单版本号；和数据库不一致时后端返回 409（防止覆盖别人的修改） */
  version: number
}

// ---------- F6：管理员查询 ----------

/** 管理员订单列表里的一行：比用户的摘要多一个 userId */
export interface AdminOrderSummaryResponse extends OrderSummaryResponse {
  userId: number
}

export type PaymentStatus = 'CREATED' | 'OPEN' | 'PAID' | 'EXPIRED' | 'FAILED'

/** 一次支付尝试。一个订单可能有多条，例如支付页过期后重新支付 */
export interface AdminPaymentResponse {
  id: number
  status: PaymentStatus
  amount: number
  currency: string
  /** 调用 Stripe 成功之前为空 */
  stripeSessionId: string | null
  /** 付款之前为空 */
  paymentIntentId: string | null
  expiresAt: string | null
  createdAt: string
  updatedAt: string
}

export interface AdminOrderDetailResponse {
  userId: number
  order: OrderResponse
  payments: AdminPaymentResponse[]
}

/** GET /api/admin/users/{id}：用户基本信息加订单统计（后端 AdminUserDetailResponse） */
export interface AdminUserDetailResponse extends UserResponse {
  /** 全部订单数 */
  orderCount: number
  /** 已支付订单数 */
  paidOrderCount: number
}
