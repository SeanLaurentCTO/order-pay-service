<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { listMyOrders } from '@/api/orders'
import { formatMoney } from '@/utils/money'
import { formatDateTime } from '@/utils/datetime'
import { ORDER_STATUSES, parseStatus, statusLabel, statusTagType } from '@/utils/order'
import type { OrderStatus, OrderSummaryResponse, PageResponse } from '@/types/api'

/**
 * 我的订单列表（F3 / R3）。
 *
 * 决定 D1 = A：筛选条件和页码存在地址栏，例如 /orders?status=PENDING&page=2。
 * 页面只做一件事：地址栏变化 → 重新查询。改筛选、翻页时只改地址栏，
 * 所以刷新、从详情页返回、分享链接都能还原同样的列表。
 */
const PAGE_SIZE = 10

const route = useRoute()
const router = useRouter()

const result = ref<PageResponse<OrderSummaryResponse> | null>(null)
const loading = ref(false)

// 从地址栏读取当前的筛选和页码。地址栏可以被随意修改，所以要校验
const status = computed(() => parseStatus(route.query.status))
/** 页面上的页码从 1 开始；请求后端时减 1（后端从 0 开始） */
const page = computed(() => {
  const n = Number(route.query.page)
  return Number.isInteger(n) && n >= 1 ? n : 1
})

async function load() {
  loading.value = true
  try {
    result.value = await listMyOrders({
      status: status.value,
      page: page.value - 1,
      size: PAGE_SIZE,
    })
  } catch {
    // 错误提示已由请求层弹出
  } finally {
    loading.value = false
  }
}

// 地址栏的查询参数一变就重新查询；immediate：进入页面时先查一次
watch(() => route.query, load, { immediate: true })

/** 改筛选：回到第 1 页。replace 而不是 push，避免每次筛选都在历史记录里留一条 */
function changeStatus(value: OrderStatus | '') {
  router.replace({ query: { ...(value ? { status: value } : {}) } })
}

function changePage(value: number) {
  router.replace({ query: { ...route.query, page: value > 1 ? String(value) : undefined } })
}

function openDetail(row: OrderSummaryResponse) {
  router.push({ name: 'order-detail', params: { id: row.id } })
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <div class="header">
        <h2 class="title">我的订单</h2>
        <el-select
          :model-value="status ?? ''"
          placeholder="全部状态"
          style="width: 140px"
          @change="changeStatus"
        >
          <el-option label="全部状态" value="" />
          <el-option v-for="s in ORDER_STATUSES" :key="s" :label="statusLabel(s)" :value="s" />
        </el-select>
      </div>
    </template>

    <el-table
      :data="result?.content ?? []"
      row-key="id"
      class="clickable"
      empty-text="还没有订单"
      @row-click="openDetail"
    >
      <el-table-column prop="orderNo" label="订单号" min-width="200" />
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
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.title {
  margin: 0;
  font-size: 18px;
}
.clickable :deep(.el-table__row) {
  cursor: pointer;
}
.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>
