import http from './http'
import type { Credentials, TokenResponse, UserResponse } from '@/types/api'

/** 认证相关接口。每个函数只负责发请求、返回数据，不处理登录状态（那是 store 的事）。 */

/** 注册：成功返回 201 和新用户信息。后端固定分配 USER 角色 */
export async function register(body: Credentials): Promise<UserResponse> {
  const { data } = await http.post<UserResponse>('/auth/register', body)
  return data
}

/** 登录：返回 JWT 和有效期 */
export async function login(body: Credentials): Promise<TokenResponse> {
  const { data } = await http.post<TokenResponse>('/auth/login', body)
  return data
}

/** 当前登录用户：用来获取邮箱和角色 */
export async function me(): Promise<UserResponse> {
  const { data } = await http.get<UserResponse>('/users/me')
  return data
}
