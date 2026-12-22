<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listProducts } from '@/api/products'
import { checkout, createOrder } from '@/api/orders'
import ProductCard from '@/components/ProductCard.vue'
import type { ProductResponse } from '@/types/api'

/**
 * 商品页：套餐按档位排成一行，附加服务单独放在下方（HANDOFF 6.2 = B，单独购买）。
 * 点"购买"：创建只含这一件商品的订单（数量固定为 1，HANDOFF 6.3 = A）→ 创建支付页 → 跳转到 Stripe。
 * 下单和支付都复用已有接口，金额仍由后端计算。
 */
const router = useRouter()
const products = ref<ProductResponse[]>([])
const loading = ref(true) // 一进页面就加载，初始值为 true，避免闪一下"暂无商品"
/** 正在购买的商品 id；不为 null 时其他按钮禁用，防止连点产生多个订单（下单接口没有幂等键） */
const buyingId = ref<number | null>(null)

const plans = computed(() =>
  products.value.filter((p) => p.kind === 'PLAN').sort((a, b) => (a.tier ?? 0) - (b.tier ?? 0)),
)
const addons = computed(() => products.value.filter((p) => p.kind === 'ADDON'))

onMounted(async () => {
  try {
    products.value = await listProducts()
  } catch {
    // 错误提示已由请求层弹出
  } finally {
    loading.value = false
  }
})

async function buy(product: ProductResponse) {
  if (buyingId.value !== null) return
  buyingId.value = product.id
  let orderId: number | null = null
  try {
    const order = await createOrder({ items: [{ productId: product.id, quantity: 1 }] })
    orderId = order.id
    const result = await checkout(order.id)
    // 离开当前页面，所以不用把 buyingId 改回 null
    window.location.href = result.checkoutUrl
  } catch {
    // 提示已由请求层弹出。订单已经建好、只是支付页没建成时，去订单详情页，在那里可以重新"去支付"
    buyingId.value = null
    if (orderId !== null) {
      router.push({ name: 'order-detail', params: { id: orderId } })
    }
  }
}
</script>

<template>
  <section class="page">
    <h2 class="title">套餐</h2>
    <p class="hint">一次性付款，不会自动续费。付款结果以 Stripe 通知为准。</p>

    <div v-if="loading" v-loading="true" class="placeholder" aria-label="正在加载商品" />
    <template v-else-if="products.length > 0">
      <div class="grid">
        <ProductCard
          v-for="p in plans"
          :key="p.id"
          :product="p"
          :loading="buyingId === p.id"
          :disabled="buyingId !== null && buyingId !== p.id"
          @buy="buy(p)"
        />
      </div>

      <template v-if="addons.length > 0">
        <h3 class="subtitle">附加服务</h3>
        <div class="grid">
          <ProductCard
            v-for="p in addons"
            :key="p.id"
            :product="p"
            :loading="buyingId === p.id"
            :disabled="buyingId !== null && buyingId !== p.id"
            @buy="buy(p)"
          />
        </div>
      </template>
    </template>
    <el-empty v-else description="暂无商品" />
  </section>
</template>

<style scoped>
.page {
  max-width: 1100px;
  margin: 0 auto;
}
.title {
  margin: 12px 0 4px;
  font-size: 28px;
  font-weight: 500;
}
.hint {
  margin: 0 0 24px;
}
.subtitle {
  margin: 40px 0 16px;
  font-size: 20px;
  font-weight: 500;
}
.placeholder {
  height: 320px;
}
/* 宽屏一行 3 个，窄屏一行 1 个 */
.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
@media (max-width: 768px) {
  .grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
