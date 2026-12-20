<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

/**
 * 登录后的整体布局（F1 / R7）：顶部导航 + 页面内容。
 */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

// 当前高亮的菜单：订单详情也高亮"我的订单"，管理后台下的页面都高亮"管理后台"
const active = computed(() => {
  if (route.path.startsWith('/admin')) return '/admin'
  if (route.path.startsWith('/orders')) return '/orders'
  return '/'
})

function logout() {
  auth.logout()
  router.replace({ name: 'login' })
}
</script>

<template>
  <el-container class="layout">
    <el-header class="header">
      <span class="brand">Order Pay</span>
      <!-- 普通链接，不用 el-menu：它的下划线高亮是后台系统的样子（V3 / R3） -->
      <nav class="menu">
        <RouterLink to="/" :class="{ active: active === '/' }">商品</RouterLink>
        <RouterLink to="/orders" :class="{ active: active === '/orders' }">我的订单</RouterLink>
        <!-- 只是不显示入口；普通用户直接访问 /admin 会被守卫拦下，调用管理接口会得到 403 -->
        <RouterLink v-if="auth.isAdmin" to="/admin" :class="{ active: active === '/admin' }">
          管理后台
        </RouterLink>
      </nav>
      <div class="user">
        <el-tag v-if="auth.isAdmin" type="warning" size="small">ADMIN</el-tag>
        <span class="email">{{ auth.user?.email }}</span>
        <el-button link type="primary" @click="logout">退出</el-button>
      </div>
    </el-header>
    <el-main>
      <RouterView />
    </el-main>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100%;
}
/* 导航和页面同色，没有分割线 */
.header {
  display: flex;
  align-items: center;
  gap: 24px;
}
.brand {
  font-size: 18px;
  font-weight: 600;
  white-space: nowrap;
  color: var(--ink);
}
.menu {
  display: flex;
  flex: 1;
  gap: 4px;
}
/* 当前页用深色文字区分 */
.menu a {
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  font-size: 15px;
  text-decoration: none;
  white-space: nowrap;
  color: var(--graphite);
  transition:
    color var(--normal),
    background-color var(--normal);
}
.menu a:hover {
  background: var(--sand);
}
.menu a.active {
  font-weight: 600;
  color: var(--ink);
}
.user {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}
.email {
  color: var(--graphite);
}
/* 手机宽度：第一行是 Logo 和退出，导航链接放到第二行；隐藏邮箱和 ADMIN 标签 */
@media (max-width: 640px) {
  .header {
    flex-wrap: wrap;
    justify-content: space-between;
    gap: 4px 8px;
    height: auto; /* el-header 默认固定 60px，放不下两行 */
    padding-top: 12px;
  }
  .menu {
    flex-basis: 100%;
    order: 1;
    margin-left: -12px; /* 抵消链接的内边距，文字和 Logo 左对齐 */
  }
  .email,
  .user .el-tag {
    display: none;
  }
}
</style>
