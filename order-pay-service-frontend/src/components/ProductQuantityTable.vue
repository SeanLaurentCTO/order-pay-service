<script setup lang="ts">
import { formatMoney } from '@/utils/money'
import type { ProductResponse } from '@/types/api'

/**
 * 商品 + 数量表格（F5 / R2）：商品页下单和订单修改对话框共用。
 *
 * 用法：<ProductQuantityTable v-model="quantities" :products="products" />
 * quantities 是 productId → 数量 的对象，0 表示不买。
 * defineModel 让父组件可以用 v-model 双向绑定，表格里改数量，父组件的对象同步变化。
 */
defineProps<{ products: ProductResponse[] }>()
const quantities = defineModel<Record<number, number>>({ required: true })

const MAX_QUANTITY = 99 // 和后端 OrderItemRequest 的 @Max(99) 一致
</script>

<template>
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
</template>
