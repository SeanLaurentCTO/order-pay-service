import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import AppLayout from '@/layouts/AppLayout.vue'
import LoginView from '@/views/LoginView.vue'
import RegisterView from '@/views/RegisterView.vue'
import ProductsView from '@/views/ProductsView.vue'

// 给路由的 meta 加上类型，写错字段名时 TypeScript 会报错
declare module 'vue-router' {
  interface RouteMeta {
    /** 需要登录 */
    requiresAuth?: boolean
    /** 需要管理员 */
    requiresAdmin?: boolean
    /** 只给普通用户（购买、我的订单）：管理员只负责查询，打开时转到管理后台 */
    requiresUser?: boolean
    /** 只给未登录的人看（登录页、注册页），已登录时直接进首页 */
    guestOnly?: boolean
  }
}

/**
 * 路由（F1 / R5）。子路由会继承父路由的 meta，
 * 所以 AppLayout 下的所有页面都自动 requiresAuth。
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { guestOnly: true } },
    { path: '/register', name: 'register', component: RegisterView, meta: { guestOnly: true } },
    {
      path: '/',
      component: AppLayout,
      meta: { requiresAuth: true },
      children: [
        // 首页就是商品页（F2）
        { path: '', name: 'home', component: ProductsView, meta: { requiresUser: true } },
        // 我的订单（F3）：按需加载
        {
          path: 'orders',
          name: 'orders',
          component: () => import('@/views/OrdersView.vue'),
          meta: { requiresUser: true },
        },
        {
          path: 'orders/:id',
          name: 'order-detail',
          component: () => import('@/views/OrderDetailView.vue'),
          meta: { requiresUser: true },
        },
        // 付款结果页（F4）：Stripe 付款完成或取消后跳回这里，地址里带 order_id
        {
          path: 'payment/success',
          name: 'payment-success',
          component: () => import('@/views/PaymentSuccessView.vue'),
          meta: { requiresUser: true },
        },
        {
          path: 'payment/cancel',
          name: 'payment-cancel',
          component: () => import('@/views/PaymentCancelView.vue'),
          meta: { requiresUser: true },
        },
        {
          path: 'admin',
          name: 'admin',
          // 按需加载：普通用户永远不会下载管理端页面的代码
          component: () => import('@/views/admin/AdminOrdersView.vue'),
          meta: { requiresAdmin: true },
        },
        // 管理员订单详情（F6）
        {
          path: 'admin/orders/:id',
          name: 'admin-order-detail',
          component: () => import('@/views/admin/AdminOrderDetailView.vue'),
          meta: { requiresAdmin: true },
        },
        // 管理员查询用户
        {
          path: 'admin/users',
          name: 'admin-users',
          component: () => import('@/views/admin/AdminUsersView.vue'),
          meta: { requiresAdmin: true },
        },
        {
          path: 'admin/users/:id',
          name: 'admin-user-detail',
          component: () => import('@/views/admin/AdminUserDetailView.vue'),
          meta: { requiresAdmin: true },
        },
      ],
    },
    // 不存在的地址回到首页
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

/**
 * 路由守卫：每次跳转前执行。
 * 这只是体验优化（不让用户看到进不去的页面），真正的权限检查在后端：
 * 即使绕过守卫，没有 token 的请求也会得到 401，普通用户调用管理接口会得到 403。
 */
router.beforeEach(async (to) => {
  const auth = useAuthStore()

  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
  if (!to.meta.requiresAuth) {
    return true
  }
  if (!auth.isLoggedIn) {
    auth.logout()
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 刷新页面后 user 是空的，重新获取一次邮箱和角色
  if (!auth.user) {
    try {
      await auth.loadUser()
    } catch {
      auth.logout()
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }

  // 管理员不能购买：首页（商品）、我的订单、付款结果页都转到管理后台。后端也会对 /api/orders/** 返回 403
  if (to.meta.requiresUser && auth.isAdmin) {
    return { name: 'admin' }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    ElMessage.warning('需要管理员权限')
    return { name: 'home' }
  }
  return true
})

export default router
