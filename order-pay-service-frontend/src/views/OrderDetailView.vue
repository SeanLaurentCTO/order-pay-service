<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { getMyOrder } from '@/api/orders'
import { formatMoney } from '@/utils/money'
import { formatDateTime } from '@/utils/datetime'
import { statusLabel, statusTagType } from '@/utils/order'
import type { OrderResponse } from '@/types/api'

/**
 * 订单详情（F3 / R4）。之后的"去支付"（F4）、修改和取消（F5）都放在这个页面上。
 */
const route = useRoute()
const router = useRouter()

const order = ref<OrderResponse | null>(null)
const loading = ref(false)

async function load() {
  const id = Number(route.params.id)
  if (!Number.isInteger(id) || id <= 0) {
    router.replace({ name: 'orders' })
    return
  }
  loading.value = true
  try {
    order.value = await getMyOrder(id)
  } catch (error) {
    // 404：订单不存在或属于别人（后端不区分，不泄露别人的订单是否存在）。
    // 提示已由请求层弹出，这里回到列表
    if (isAxiosError(error) && error.response?.status === 404) {
      router.replace({ name: 'orders' })
    }
  } finally {
    loading.value = false
  }
}

// 从一个详情直接跳到另一个详情时，组件会被复用，所以要监听 id 的变化
watch(() => route.params.id, load, { immediate: true })

/** 从列表进来就返回列表（保留筛选和页码）；直接打开链接时没有上一页，去列表 */
function back() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push({ name: 'orders' })
  }
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <div class="header">
        <el-button link @click="back">← 返回</el-button>
        <h2 class="title">订单详情</h2>
      </div>
    </template>

    <template v-if="order">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusTagType(order.status)">{{ statusLabel(order.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="总价">
          <strong>{{ formatMoney(order.totalAmount, order.currency) }}</strong>
        </el-descriptions-item>
        <el-descriptions-item label="备注">{{ order.note ?? '—' }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{
          formatDateTime(order.createdAt)
        }}</el-descriptions-item>
        <el-descriptions-item label="付款时间">{{
          formatDateTime(order.paidAt)
        }}</el-descriptions-item>
      </el-descriptions>

      <!-- 商品名和单价是下单时的快照：商品以后改名、改价，这里不变 -->
      <h3 class="section">商品明细</h3>
      <el-table :data="order.items" row-key="productId">
        <el-table-column prop="productName" label="商品" min-width="220" />
        <el-table-column label="单价" width="140">
          <template #default="{ row }">{{ formatMoney(row.unitPrice, order.currency) }}</template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="100" />
        <el-table-column label="小计" width="140">
          <template #default="{ row }">{{ formatMoney(row.lineAmount, order.currency) }}</template>
        </el-table-column>
      </el-table>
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
.section {
  margin: 24px 0 12px;
  font-size: 16px;
}
</style>
