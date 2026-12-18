import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/auth'
import type { Credentials, UserResponse } from '@/types/api'

const TOKEN_KEY = 'orderpay.token'
const EXPIRES_KEY = 'orderpay.tokenExpiresAt'

/**
 * 登录状态（F1 / R4，决定 D3：token 存在 localStorage）。
 *
 * localStorage 让刷新页面、关闭标签页后仍保持登录。token 本身 30 分钟过期，
 * 所以同时记下过期时间，过期后在前端直接视为未登录，不用等后端返回 401。
 *
 * 注意：前端知道"是不是管理员"只是为了决定显示哪些菜单，真正的权限检查在后端。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(localStorage.getItem(TOKEN_KEY))
  const expiresAt = ref<number>(Number(localStorage.getItem(EXPIRES_KEY) ?? 0))
  /** 当前用户。刷新页面后为空，由路由守卫调用 loadUser() 重新获取 */
  const user = ref<UserResponse | null>(null)

  const isLoggedIn = computed(() => token.value !== null && Date.now() < expiresAt.value)
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  async function login(credentials: Credentials) {
    const result = await authApi.login(credentials)
    token.value = result.accessToken
    expiresAt.value = Date.now() + result.expiresIn * 1000
    localStorage.setItem(TOKEN_KEY, token.value)
    localStorage.setItem(EXPIRES_KEY, String(expiresAt.value))
    await loadUser()
  }

  /** 注册成功后直接用同一组账号密码登录（F1 / R6） */
  async function register(credentials: Credentials) {
    await authApi.register(credentials)
    await login(credentials)
  }

  async function loadUser() {
    user.value = await authApi.me()
  }

  function logout() {
    token.value = null
    expiresAt.value = 0
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(EXPIRES_KEY)
  }

  // 启动时发现 token 已过期，直接清掉
  if (token.value && !isLoggedIn.value) {
    logout()
  }

  return { token, expiresAt, user, isLoggedIn, isAdmin, login, register, loadUser, logout }
})
