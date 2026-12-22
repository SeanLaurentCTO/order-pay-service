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

// 当前高亮的菜单：订单详情也高亮"我的订单"；管理员的用户页高亮"用户"，其余管理页高亮"订单"
const active = computed(() => {
  if (route.path.startsWith('/admin/users')) return '/admin/users'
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
        <!-- 管理员只能查询，普通用户只能购买。这里只是不显示入口：直接访问会被守卫拦下，后端也会返回 403 -->
        <template v-if="auth.isAdmin">
          <RouterLink to="/admin" :class="{ active: active === '/admin' }">订单</RouterLink>
          <RouterLink to="/admin/users" :class="{ active: active === '/admin/users' }">
            用户
          </RouterLink>
        </template>
        <template v-else>
          <RouterLink to="/" :class="{ active: active === '/' }">商品</RouterLink>
          <RouterLink to="/orders" :class="{ active: active === '/orders' }">我的订单</RouterLink>
        </template>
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
