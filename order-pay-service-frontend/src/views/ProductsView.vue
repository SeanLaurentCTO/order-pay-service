<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listProducts } from '@/api/products'
import { createOrder } from '@/api/orders'
import { formatMoney } from '@/utils/money'
import ProductCard from '@/components/ProductCard.vue'
import type { ProductResponse } from '@/types/api'

/**
 * 商品页（F2 / R3，V2 改为卡片网格）：选择数量 → 下单 → 跳转到订单详情（F3 决定 D2 = A）。
 * 决定 A：选择结果不保存（没有购物车），刷新页面后清空。
 */
const router = useRouter()
const products = ref<ProductResponse[]>([])
const loading = ref(true) // 一进页面就加载，初始值为 true，避免闪一下"暂无商品"
/** 每个商品选了几件：productId → 数量 */
const quantities = reactive<Record<number, number>>({})
const note = ref('')
const submitting = ref(false)

onMounted(async () => {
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
  <section class="page" :class="{ 'has-bar': selected.length > 0 }">
    <h2 class="title">商品</h2>

    <!-- 加载中：和卡片同形状的占位，加载完成时排版不跳动（V3 / R4） -->
    <div v-if="loading" class="grid" aria-busy="true" aria-label="正在加载商品">
      <div v-for="n in 5" :key="n" class="skeleton">
        <div class="skeleton-image" />
        <div class="skeleton-line" />
        <div class="skeleton-line short" />
      </div>
    </div>
    <div v-else-if="products.length > 0" class="grid">
      <ProductCard v-for="p in products" :key="p.id" v-model="quantities[p.id]" :product="p" />
    </div>
    <el-empty v-else description="暂无商品" />

    <!-- 下单区：选了商品才从底部滑入，全部清零后滑出（V3 决定 D2 = A） -->
    <Transition name="bar">
      <div v-if="selected.length > 0" class="order-bar">
        <el-input
          v-model="note"
          type="textarea"
          :autosize="{ minRows: 1, maxRows: 4 }"
          maxlength="500"
          aria-label="备注"
          placeholder="备注（可选，最多 500 字）"
        />
        <div class="summary">
          <span>
            预估总价：<strong class="total">{{ formatMoney(estimatedTotal, currency) }}</strong>
            <span class="hint">（以下单后的金额为准）</span>
          </span>
          <el-button type="primary" :loading="submitting" @click="submit">提交订单</el-button>
        </div>
      </div>
    </Transition>
  </section>
</template>

<style scoped>
.page {
  max-width: 1440px;
  margin: 0 auto;
}
/* 给固定在底部的下单区留出空间，最后一行商品不会被挡住 */
.page.has-bar {
  padding-bottom: 200px;
}
.title {
  margin: 12px 0 24px;
  font-size: 28px;
  font-weight: 500;
}
/* 宽屏每行 5 个；minmax(0, 1fr) 防止长商品名把列撑宽 */
.grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 24px 16px;
}
@media (max-width: 1100px) {
  .grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 640px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.skeleton-image {
  aspect-ratio: 4 / 3;
  background: var(--sand);
  border-radius: var(--radius-card);
}
.skeleton-line {
  width: 70%;
  height: 16px;
  margin: 14px 12px 0;
  background: var(--sand);
  border-radius: var(--radius-pill);
}
.skeleton-line.short {
  width: 35%;
}

/* 参考 Grok 的输入框：白底、大圆角、细边框加淡阴影 */
.order-bar {
  position: fixed;
  right: 16px;
  bottom: 24px;
  left: 16px;
  z-index: 10;
  box-sizing: border-box;
  max-width: 760px;
  margin: 0 auto;
  padding: 12px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 28px;
  box-shadow: 0 4px 16px rgb(44 44 43 / 8%);
  transition: border-color var(--normal);
}
/* 输入框自己没有边框，焦点显示在整个下单区的边框上 */
.order-bar:has(textarea:focus) {
  border-color: var(--ink);
}
.order-bar :deep(.el-textarea__inner) {
  background: transparent;
  box-shadow: none;
  resize: none;
}
.summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 12px;
  margin-top: 8px;
  padding-left: 12px;
}
.total {
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}
.hint {
  font-size: 12px;
}

.bar-enter-active,
.bar-leave-active {
  transition:
    transform var(--slow) ease-out,
    opacity var(--slow) ease-out;
}
.bar-enter-from,
.bar-leave-to {
  opacity: 0;
  transform: translateY(calc(100% + 24px));
}
</style>
