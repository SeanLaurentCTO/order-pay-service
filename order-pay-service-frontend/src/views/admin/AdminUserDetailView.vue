<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { getAdminUser } from '@/api/admin'
import { formatDateTime } from '@/utils/datetime'
import type { AdminUserDetailResponse } from '@/types/api'

/**
 * 管理员用户详情：基本信息和订单统计。只能查看。
 * "查看订单"跳到全部订单页，并按这个用户 ID 筛选（复用已有的 userId 条件）。
 */
const route = useRoute()
const router = useRouter()

const user = ref<AdminUserDetailResponse | null>(null)
const loading = ref(false)

async function load() {
  const id = Number(route.params.id)
  if (!Number.isInteger(id) || id <= 0) {
    router.replace({ name: 'admin-users' })
    return
  }
  loading.value = true
  try {
    user.value = await getAdminUser(id)
  } catch (error) {
    // 提示已由请求层弹出；用户不存在时回到列表
    if (isAxiosError(error) && error.response?.status === 404) {
      router.replace({ name: 'admin-users' })
    }
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, load, { immediate: true })

/** 从列表进来就返回列表（保留筛选和页码）；直接打开链接时去列表 */
function back() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push({ name: 'admin-users' })
  }
}

function openOrders() {
  if (user.value) router.push({ name: 'admin', query: { userId: String(user.value.id) } })
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <div class="header">
        <el-button link @click="back">← 返回</el-button>
        <h2 class="title">用户详情</h2>
      </div>
    </template>

    <template v-if="user">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="用户 ID">{{ user.id }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ user.email }}</el-descriptions-item>
        <el-descriptions-item label="角色">
          <el-tag :type="user.role === 'ADMIN' ? 'warning' : 'info'">
            {{ user.role === 'ADMIN' ? '管理员' : '用户' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ formatDateTime(user.createdAt) }}</el-descriptions-item>
        <el-descriptions-item label="订单数">{{ user.orderCount }}</el-descriptions-item>
        <el-descriptions-item label="已支付订单数">{{ user.paidOrderCount }}</el-descriptions-item>
      </el-descriptions>

      <el-button v-if="user.orderCount > 0" class="orders" type="primary" @click="openOrders">
        查看该用户的订单
      </el-button>
    </template>
  </el-card>
</template>

<style scoped>
.header {
  display: flex;
  align-items: center;
  gap: 12px;
}
.title {
  margin: 0;
  font-size: 18px;
}
.orders {
  margin-top: 16px;
}
</style>
