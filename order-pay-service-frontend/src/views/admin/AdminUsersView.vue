<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchUsers } from '@/api/admin'
import { formatDateTime } from '@/utils/datetime'
import type { PageResponse, UserResponse } from '@/types/api'

/**
 * 管理员用户列表：按邮箱片段筛选，按 id 升序。
 * 和全部订单页一样，条件存在地址栏（刷新、从详情返回后保持不变），地址栏变化 → 重新查询。
 */
const PAGE_SIZE = 20

const route = useRoute()
const router = useRouter()

const result = ref<PageResponse<UserResponse> | null>(null)
const loading = ref(false)
/** 还没提交的邮箱条件 */
const email = ref('')

/** 页面上的页码从 1 开始；请求后端时减 1 */
const page = computed(() => {
  const n = Number(route.query.page)
  return Number.isInteger(n) && n >= 1 ? n : 1
})

async function load() {
  loading.value = true
  try {
    result.value = await searchUsers({
      email: email.value || undefined,
      page: page.value - 1,
      size: PAGE_SIZE,
    })
  } catch {
    // 错误提示已由请求层弹出
  } finally {
    loading.value = false
  }
}

watch(
  () => route.query,
  (query) => {
    email.value = typeof query.email === 'string' ? query.email : ''
    load()
  },
  { immediate: true },
)

async function search() {
  const before = route.fullPath
  await router.replace({ query: { email: email.value.trim() || undefined } })
  // 条件没变时地址栏不变，watch 不会触发；这时点"查询"就是想刷新列表
  if (route.fullPath === before) load()
}

function reset() {
  email.value = ''
  search()
}

function changePage(value: number) {
  router.replace({ query: { ...route.query, page: value > 1 ? String(value) : undefined } })
}

function openDetail(row: UserResponse) {
  router.push({ name: 'admin-user-detail', params: { id: row.id } })
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <h2 class="title">全部用户</h2>
    </template>

    <form class="filters" @submit.prevent="search">
      <el-input
        v-model="email"
        class="email"
        maxlength="254"
        aria-label="邮箱"
        placeholder="邮箱（包含即可）"
        clearable
      />
      <div>
        <el-button type="primary" native-type="submit">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </form>

    <el-table
      :data="result?.content ?? []"
      row-key="id"
      class="clickable"
      empty-text="没有符合条件的用户"
      @row-click="openDetail"
    >
      <el-table-column prop="id" label="用户 ID" width="100" />
      <el-table-column prop="email" label="邮箱" min-width="260" />
      <el-table-column label="角色" width="100">
        <template #default="{ row }">
          <el-tag :type="row.role === 'ADMIN' ? 'warning' : 'info'">
            {{ row.role === 'ADMIN' ? '管理员' : '用户' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-if="result && result.totalElements > 0"
      class="pagination"
      layout="total, prev, pager, next"
      :total="result.totalElements"
      :page-size="PAGE_SIZE"
      :current-page="page"
      @current-change="changePage"
    />
  </el-card>
</template>

<style scoped>
.title {
  margin: 0;
  font-size: 18px;
}
.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;
}
.email {
  width: 300px;
}
.clickable :deep(.el-table__row) {
  cursor: pointer;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
