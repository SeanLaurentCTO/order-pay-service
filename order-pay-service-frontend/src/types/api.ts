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
