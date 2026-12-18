import axios, { AxiosError } from 'axios'
import { ElMessage } from 'element-plus'
import type { ProblemDetail } from '@/types/api'

/**
 * 统一的请求实例（F1 / R3）。所有接口都通过它发出，所以下面三件事只需要写一次：
 *   1. 自动带上 Authorization: Bearer <token>
 *   2. 按后端的 ProblemDetail 格式弹出错误提示
 *   3. 收到 401 时退出登录、跳转登录页
 *
 * baseURL 是相对路径 /api：开发时由 Vite 代理转发，部署后由 nginx 转发，代码不用改。
 */
const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

interface HttpHooks {
  /** 当前的 token，没有登录时返回 null */
  getToken: () => string | null
  /** 带着 token 的请求被后端拒绝（401）时调用：通常是 token 过期 */
  onUnauthorized: () => void
}

let hooks: HttpHooks = {
  getToken: () => null,
  onUnauthorized: () => {},
}

/** 在 main.ts 里调用一次，注入 token 来源和 401 的处理方式。 */
export function configureHttp(value: HttpHooks) {
  hooks = value
}

// 请求拦截器：有 token 就带上
http.interceptors.request.use((config) => {
  const token = hooks.getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：成功直接返回；失败统一提示，再把错误继续抛给调用方（用于结束 loading 等）
http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ProblemDetail>) => {
    ElMessage.error(toMessage(error))

    // 只有"带了 token 还被拒绝"才算登录失效。
    // 登录接口密码错误时后端也返回 401，但那次请求没有 token，不应该触发跳转
    const sentToken = Boolean(error.config?.headers?.Authorization)
    if (error.response?.status === 401 && sentToken) {
      hooks.onUnauthorized()
    }
    return Promise.reject(error)
  },
)

/** 把错误转换成给用户看的一句话。 */
function toMessage(error: AxiosError<ProblemDetail>): string {
  if (!error.response) {
    return '无法连接服务器，请确认后端已启动'
  }
  const problem = error.response.data
  // 400 校验失败：列出字段错误，例如 "email: must be a well-formed email address"
  if (problem?.errors?.length) {
    return problem.errors.map((e) => `${e.field}: ${e.message}`).join('；')
  }
  return problem?.detail ?? `请求失败（${error.response.status}）`
}

export default http
