import http from './http'
import type { ProductResponse } from '@/types/api'

/** 在售商品列表。公开接口，不登录也能调用 */
export async function listProducts(): Promise<ProductResponse[]> {
  const { data } = await http.get<ProductResponse[]>('/products')
  return data
}
