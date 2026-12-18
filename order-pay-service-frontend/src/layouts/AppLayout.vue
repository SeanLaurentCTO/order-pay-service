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
      <el-menu mode="horizontal" :default-active="active" router :ellipsis="false" class="menu">
        <el-menu-item index="/">商品</el-menu-item>
        <el-menu-item index="/orders">我的订单</el-menu-item>
        <!-- 只是不显示入口；普通用户直接访问 /admin 会被守卫拦下，调用管理接口会得到 403 -->
        <el-menu-item v-if="auth.isAdmin" index="/admin">管理后台</el-menu-item>
      </el-menu>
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
.header {
  display: flex;
  align-items: center;
  gap: 24px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
}
.brand {
  font-size: 18px;
  font-weight: 600;
}
.menu {
  flex: 1;
  border-bottom: none;
}
.user {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}
.email {
  color: #606266;
}
</style>
