<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchOrders } from '@/api/admin'
import { formatMoney } from '@/utils/money'
import { formatDateTime, localDateToUtc } from '@/utils/datetime'
import { ORDER_STATUSES, parseStatus, statusLabel, statusTagType } from '@/utils/order'
import type { AdminOrderSummaryResponse, OrderStatus, PageResponse } from '@/types/api'

/**
 * 管理员订单列表（F6 / R2）。
 *
 * 和"我的订单"一样，条件存在地址栏，地址栏变化 → 重新查询。
 * 不同的是这里有一份表单（决定 D1 = A）：修改表单不会请求，点"查询"才写入地址栏。
 */
const PAGE_SIZE = 20

const route = useRoute()
const router = useRouter()

const result = ref<PageResponse<AdminOrderSummaryResponse> | null>(null)
const loading = ref(false)

/** 还没提交的筛选条件 */
const form = reactive({
  status: '' as OrderStatus | '',
  userId: '',
  orderNo: '',
  /** [开始, 结束]，格式 YYYY-MM-DD；清空时 Element Plus 会设为 null */
  dates: null as [string, string] | null,
})

/** 地址栏参数可能是数组（?a=1&a=2）或不存在，只取普通字符串 */
function text(value: unknown): string {
  return typeof value === 'string' ? value : ''
}

/** 页面上的页码从 1 开始；请求后端时减 1 */
const page = computed(() => {
  const n = Number(route.query.page)
  return Number.isInteger(n) && n >= 1 ? n : 1
})

/** 用地址栏的条件填充表单：刷新、从详情返回后，表单和列表保持一致 */
function fillForm() {
  const { query } = route
  const userId = text(query.userId)
  const from = text(query.from)
  const to = text(query.to)
  form.status = parseStatus(query.status) ?? ''
  form.userId = /^[1-9]\d*$/.test(userId) ? userId : ''
  form.orderNo = text(query.orderNo)
  form.dates = localDateToUtc(from) && localDateToUtc(to) ? [from, to] : null
}

async function load() {
  loading.value = true
  try {
    result.value = await searchOrders({
      status: form.status || undefined,
      userId: form.userId ? Number(form.userId) : undefined,
      orderNo: form.orderNo || undefined,
      from: localDateToUtc(form.dates?.[0]),
      to: localDateToUtc(form.dates?.[1], 1), // 第二天 0 点，包含结束当天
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
  () => {
    fillForm()
    load()
  },
  { immediate: true },
)

/** 查询：把表单写入地址栏，回到第 1 页 */
async function search() {
  const before = route.fullPath
  await router.replace({
    query: {
      status: form.status || undefined,
      userId: form.userId || undefined,
      orderNo: form.orderNo.trim() || undefined,
      from: form.dates?.[0],
      to: form.dates?.[1],
    },
  })
  // 条件没变时地址栏不变，watch 不会触发；这时点"查询"就是想刷新列表
  if (route.fullPath === before) load()
}

function reset() {
  Object.assign(form, { status: '', userId: '', orderNo: '', dates: null })
  search()
}

function changePage(value: number) {
  router.replace({ query: { ...route.query, page: value > 1 ? String(value) : undefined } })
}

function openDetail(row: AdminOrderSummaryResponse) {
  router.push({ name: 'admin-order-detail', params: { id: row.id } })
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <h2 class="title">全部订单</h2>
    </template>

    <!-- 原生 submit：点"查询"和在输入框里按回车，走同一个函数 -->
    <form class="filters" @submit.prevent="search">
      <el-select v-model="form.status" placeholder="全部状态" aria-label="状态" class="status">
        <el-option label="全部状态" value="" />
        <el-option v-for="s in ORDER_STATUSES" :key="s" :label="statusLabel(s)" :value="s" />
      </el-select>
      <el-input
        :model-value="form.userId"
        class="user-id"
        maxlength="15"
        inputmode="numeric"
        aria-label="用户 ID"
        placeholder="用户 ID"
        @update:model-value="(v: string) => (form.userId = v.replace(/\D|^0+/g, ''))"
      />
      <el-input
        v-model="form.orderNo"
        class="order-no"
        maxlength="32"
        aria-label="订单号"
        placeholder="完整订单号"
        clearable
      />
      <div class="dates">
        <el-date-picker
          v-model="form.dates"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="下单开始日期"
          end-placeholder="下单结束日期"
        />
      </div>
      <div>
        <el-button type="primary" native-type="submit">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </form>

    <el-table
      :data="result?.content ?? []"
      row-key="id"
      class="clickable"
      empty-text="没有符合条件的订单"
      @row-click="openDetail"
    >
      <el-table-column prop="orderNo" label="订单号" min-width="220" />
      <el-table-column prop="userId" label="用户 ID" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="总价" width="120">
        <template #default="{ row }">{{ formatMoney(row.totalAmount, row.currency) }}</template>
      </el-table-column>
      <el-table-column label="下单时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="付款时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.paidAt) }}</template>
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
.status {
  width: 130px;
}
.user-id {
  width: 120px;
}
.order-no {
  width: 260px;
}
.dates {
  width: 300px;
  max-width: 100%;
}
.dates :deep(.el-date-editor) {
  box-sizing: border-box;
  width: 100%;
  border-radius: var(--radius-pill);
}
.clickable :deep(.el-table__row) {
  cursor: pointer;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
