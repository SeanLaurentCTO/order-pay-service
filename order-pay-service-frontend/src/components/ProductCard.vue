<script setup lang="ts">
import { formatMoney } from '@/utils/money'
import type { ProductResponse } from '@/types/api'

/**
 * 商品卡片（V2 / R1）：图片占位、商品名、价格、数量。
 * 用法：<ProductCard v-model="quantities[p.id]" :product="p" />，数量 0 表示不买。
 */
defineProps<{ product: ProductResponse }>()
const quantity = defineModel<number>({ default: 0 })

const MAX_QUANTITY = 99 // 和后端 OrderItemRequest 的 @Max(99) 一致
</script>

<template>
  <article class="card" :class="{ selected: quantity > 0 }">
    <!-- 图片占位：后端还没有图片字段，以后在这里放 <img> -->
    <div class="image" aria-hidden="true" />
    <div class="body">
      <h3 class="name" :title="product.name">{{ product.name }}</h3>
      <p class="price">{{ formatMoney(product.price, product.currency) }}</p>
      <el-input-number
        v-model="quantity"
        :min="0"
        :max="MAX_QUANTITY"
        size="small"
        :aria-label="`${product.name} 数量`"
      />
    </div>
  </article>
</template>

<style scoped>
/* 没有描边和底色，靠留白分隔（V3 / R3） */
.card {
  display: flex;
  flex-direction: column;
  border-radius: var(--radius-card);
  transition: box-shadow var(--normal);
}
/* 已选中的商品：出现炭黑外框。用 box-shadow 画，不占空间，不会让排版跳动 */
.card.selected {
  box-shadow: 0 0 0 2px var(--ink);
}
.image {
  aspect-ratio: 4 / 3;
  background: var(--sand);
  border-radius: var(--radius-card);
  transition: background-color var(--normal);
}
.card:hover .image {
  background: var(--sand-deep);
}
.body {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-start;
  padding: 12px 12px 16px;
}
/* 最多 3 行，超出显示省略号 */
.name {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  font-size: 16px;
  font-weight: 500;
  line-height: 1.4;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  line-clamp: 3;
}
/* margin-top: auto 把价格和数量推到底部，商品名行数不同时，同一行的卡片仍然对齐 */
.price {
  margin: auto 0 12px;
  padding-top: 4px;
  font-size: 22px;
  font-weight: 500;
  line-height: 1.3;
  color: var(--ink);
  font-variant-numeric: tabular-nums;
}
</style>
