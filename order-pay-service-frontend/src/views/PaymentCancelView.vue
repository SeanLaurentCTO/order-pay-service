<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { checkout } from '@/api/orders'

/**
 * 取消付款页（F4 / R4）：用户在 Stripe 支付页点了"返回"。
 * 订单不受影响，仍然是待支付；支付页也还没过期，"重新支付"会拿到同一个链接（后端决定 2A）
 */
const route = useRoute()
const router = useRouter()

const orderId = Number(route.query.order_id)
const valid = Number.isInteger(orderId) && orderId > 0
const paying = ref(false)

async function payAgain() {
  if (paying.value) return
  paying.value = true
  try {
    const result = await checkout(orderId)
    window.location.href = result.checkoutUrl
  } catch {
    // 提示已由请求层弹出（例如订单已不是待支付，409）
    paying.value = false
  }
}

function openOrder() {
  router.push({ name: 'order-detail', params: { id: orderId } })
}
</script>

<template>
  <el-card>
    <el-result icon="info" title="已取消支付">
      <template #sub-title>没有扣款，订单仍为待支付，可以稍后再付。</template>
      <template #extra>
        <template v-if="valid">
          <el-button type="primary" :loading="paying" @click="payAgain">重新支付</el-button>
          <el-button @click="openOrder">返回订单</el-button>
        </template>
        <el-button v-else type="primary" @click="router.push({ name: 'orders' })">
          我的订单
        </el-button>
      </template>
    </el-result>
  </el-card>
</template>
