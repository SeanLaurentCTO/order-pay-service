<script setup lang="ts">
import { formatMoney } from '@/utils/money'
import type { ProductResponse } from '@/types/api'

/**
 * 商品卡片：名称、定位、价格、用量、功能清单和购买按钮（数据全部来自后端，HANDOFF 6.1 方案 A）。
 * 每次只买一件（HANDOFF 6.3 = A，不显示数量）。点击按钮发出 buy 事件，下单由页面处理。
 * 档位样式只跟着 tier 走：1 细线框，2 墨色实底，3 夜色实底；附加服务（tier 为 null）用细线框。
 */
defineProps<{ product: ProductResponse; loading?: boolean; disabled?: boolean }>()
defineEmits<{ buy: [] }>()
</script>

<template>
  <article class="card" :class="`tier-${product.tier ?? 1}`">
    <h3 class="name">{{ product.name }}</h3>
    <p class="tagline">{{ product.tagline }}</p>
    <p class="price">{{ formatMoney(product.price, product.currency) }}</p>
    <p v-if="product.quotaText" class="quota">{{ product.quotaText }}</p>
    <ul class="features">
      <li v-for="f in product.features" :key="f">{{ f }}</li>
    </ul>
    <el-button
      class="buy"
      :type="product.tier === 1 || product.tier === null ? 'primary' : 'default'"
      :loading="loading"
      :disabled="disabled"
      @click="$emit('buy')"
    >
      购买 {{ product.name }}
    </el-button>
  </article>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  padding: 24px;
  border: 1px solid var(--ink);
  border-radius: var(--radius-card);
}
.tier-2 {
  background: var(--ink);
  color: #fff;
}
.tier-3 {
  background: var(--night);
  border-color: var(--night);
  color: #fff;
}
.tier-2 .name,
.tier-3 .name,
.tier-2 .price,
.tier-3 .price {
  color: #fff;
}
.name {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}
.tagline {
  margin: 4px 0 0;
}
.price {
  margin: 16px 0 0;
  font-size: 28px;
  font-weight: 500;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}
.quota {
  margin: 0;
  font-size: 14px;
}
/* margin-bottom: auto 把按钮推到底部，功能条数不同时同一行的按钮仍然对齐 */
.features {
  margin: 16px 0 auto;
  padding-left: 20px;
  font-size: 14px;
}
.buy {
  margin-top: 24px;
}
</style>
