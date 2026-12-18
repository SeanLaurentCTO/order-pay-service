<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listProducts } from '@/api/products'
import { createOrder } from '@/api/orders'
import { formatMoney } from '@/utils/money'
import type { ProductResponse } from '@/types/api'

/**
 * 商品页（F2 / R3）：选择数量 → 下单 → 跳转到订单详情（F3 决定 D2 = A）。
 * 决定 A：选择结果不保存（没有购物车），刷新页面后清空。
 */
const router = useRouter()
const products = ref<ProductResponse[]>([])
const loading = ref(false)
/** 每个商品选了几件：productId → 数量 */
const quantities = reactive<Record<number, number>>({})
const note = ref('')
const submitting = ref(false)

const MAX_QUANTITY = 99 // 和后端 OrderItemRequest 的 @Max(99) 一致

onMounted(async () => {
  loading.value = true
  try {
    products.value = await listProducts()
    resetQuantities()
  } catch {
    // 错误提示已由请求层弹出
  } finally {
    loading.value = false
  }
})

function resetQuantities() {
  for (const p of products.value) quantities[p.id] = 0
}

/** 数量大于 0 的商品，就是要提交的明细 */
const selected = computed(() =>
  products.value
    .filter((p) => (quantities[p.id] ?? 0) > 0)
    .map((p) => ({ product: p, quantity: quantities[p.id]! })),
)

/**
 * 预估总价：只用于展示。真正的总价由后端按数据库价格计算，
 * 下单成功后显示的是响应里的 totalAmount（客户端不能决定金额）
 */
const estimatedTotal = computed(() =>
  selected.value.reduce((sum, s) => sum + s.product.price * s.quantity, 0),
)
/** 种子数据都是 USD；后端会拒绝混合币种的订单 */
const currency = computed(() => products.value[0]?.currency ?? 'USD')

async function submit() {
  // 提交中直接忽略，防止连点产生两个订单（后端下单接口没有幂等键）
  if (submitting.value || selected.value.length === 0) return
  submitting.value = true
  try {
    const order = await createOrder({
      items: selected.value.map((s) => ({ productId: s.product.id, quantity: s.quantity })),
      note: note.value.trim() || undefined,
    })
    ElMessage.success(`下单成功：${order.orderNo}`)
    // 跳转到详情页，下一步在那里"去支付"（F4）
    router.push({ name: 'order-detail', params: { id: order.id } })
  } catch {
    // 错误提示已由请求层弹出，例如商品已下架（400）
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-card v-loading="loading">
    <template #header>
      <h2 class="title">商品</h2>
    </template>

    <el-table :data="products" row-key="id">
      <el-table-column prop="name" label="商品" min-width="220" />
      <el-table-column label="单价" width="140">
        <template #default="{ row }">{{ formatMoney(row.price, row.currency) }}</template>
      </el-table-column>
      <el-table-column label="数量" width="180">
        <template #default="{ row }">
          <el-input-number v-model="quantities[row.id]" :min="0" :max="MAX_QUANTITY" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="小计" width="140">
        <template #default="{ row }">
          {{ formatMoney(row.price * (quantities[row.id] ?? 0), row.currency) }}
        </template>
      </el-table-column>
    </el-table>

    <div class="order-form">
      <el-input
        v-model="note"
        type="textarea"
        :rows="2"
        maxlength="500"
        show-word-limit
        placeholder="备注（可选）"
      />
      <div class="summary">
        <span>
          预估总价：<strong>{{ formatMoney(estimatedTotal, currency) }}</strong>
          <span class="hint">（以下单后的金额为准）</span>
        </span>
        <el-button
          type="primary"
          :loading="submitting"
          :disabled="selected.length === 0"
          @click="submit"
        >
          提交订单
        </el-button>
      </div>
    </div>
  </el-card>
</template>

<style scoped>
.title {
  margin: 0;
  font-size: 18px;
}
.order-form {
  margin-top: 16px;
}
.summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
}
.hint {
  color: #909399;
  font-size: 12px;
}
</style>
