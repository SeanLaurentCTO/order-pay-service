<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMyOrder } from '@/api/orders'
import { formatMoney } from '@/utils/money'
import type { OrderResponse } from '@/types/api'

/**
 * 付款成功页（F4 / R3）。
 *
 * 跳到这个页面不代表已经付款：这个地址谁都能打开，也可能在 Webhook 到达之前就打开了。
 * 只有 Webhook 把订单改成 PAID 才算数，所以这里反复查询订单状态（决定 D1 = A）：
 * 每 2 秒一次，最多 15 次（30 秒）。Webhook 一般 1~2 秒就到。
 */
const POLL_INTERVAL_MS = 2000
const MAX_ATTEMPTS = 15

type State = 'checking' | 'paid' | 'timeout' | 'error'

const route = useRoute()
const router = useRouter()

const state = ref<State>('checking')
const order = ref<OrderResponse | null>(null)
const orderId = Number(route.query.order_id)
let attempts = 0
let timer: ReturnType<typeof setTimeout> | undefined

async function poll() {
  attempts++
  try {
    order.value = await getMyOrder(orderId)
  } catch {
    // 404、网络错误等：提示已由请求层弹出，不再继续查询
    state.value = 'error'
    return
  }
  if (order.value.status === 'PAID') {
    state.value = 'paid'
  } else if (attempts >= MAX_ATTEMPTS) {
    state.value = 'timeout'
  } else {
    // 用 setTimeout 串行查询：上一次请求返回后才安排下一次，请求慢时也不会堆积
    timer = setTimeout(poll, POLL_INTERVAL_MS)
  }
}

onMounted(() => {
  if (!Number.isInteger(orderId) || orderId <= 0) {
    state.value = 'error'
    return
  }
  poll()
})

// 离开页面时停止查询
onUnmounted(() => clearTimeout(timer))

function openOrder() {
  router.push({ name: 'order-detail', params: { id: orderId } })
}
</script>

<template>
  <el-card>
    <el-result v-if="state === 'checking'" icon="info" title="支付确认中…">
      <template #sub-title>正在等待支付结果，通常只需要几秒钟</template>
      <template #extra>
        <!-- 用 Element Plus 自带的加载动画，不额外引入图标库 -->
        <div v-loading="true" class="spinner" />
      </template>
    </el-result>

    <el-result v-else-if="state === 'paid' && order" icon="success" title="支付成功">
      <template #sub-title>
        订单 {{ order.orderNo }} 已支付 {{ formatMoney(order.totalAmount, order.currency) }}
      </template>
      <template #extra>
        <el-button type="primary" @click="openOrder">查看订单</el-button>
        <el-button @click="router.push({ name: 'home' })">继续购物</el-button>
      </template>
    </el-result>

    <!-- 超时不等于失败：例如本地 Stripe CLI 没开，Webhook 暂时没送到 -->
    <el-result v-else-if="state === 'timeout'" icon="warning" title="支付结果确认中">
      <template #sub-title>
        暂时还没收到支付结果。如果已经付款，请稍后在订单详情中查看，不要重复付款。
      </template>
      <template #extra>
        <el-button type="primary" @click="openOrder">查看订单</el-button>
      </template>
    </el-result>

    <el-result v-else icon="error" title="无法查询订单">
      <template #extra>
        <el-button type="primary" @click="router.push({ name: 'orders' })">我的订单</el-button>
      </template>
    </el-result>
  </el-card>
</template>

<style scoped>
.spinner {
  width: 48px;
  height: 48px;
}
</style>
