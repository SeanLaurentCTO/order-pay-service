<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { ElMessage } from 'element-plus'
import { getAdminOrder } from '@/api/admin'
import { formatMoney } from '@/utils/money'
import { formatDateTime } from '@/utils/datetime'
import { paymentStatusLabel, paymentStatusTagType, statusLabel, statusTagType } from '@/utils/order'
import type { AdminOrderDetailResponse } from '@/types/api'

/**
 * 管理员订单详情（F6 / R3）：订单信息 + 全部支付记录。
 * 只能查看：付款、修改、取消都属于下单用户，后端也没有对应的管理员接口。
 */
const route = useRoute()
const router = useRouter()

const detail = ref<AdminOrderDetailResponse | null>(null)
const loading = ref(false)

async function load() {
  const id = Number(route.params.id)
  if (!Number.isInteger(id) || id <= 0) {
    router.replace({ name: 'admin' })
    return
  }
  loading.value = true
  try {
    detail.value = await getAdminOrder(id)
  } catch (error) {
    // 提示已由请求层弹出；订单不存在时回到列表
    if (isAxiosError(error) && error.response?.status === 404) {
      router.replace({ name: 'admin' })
    }
  } finally {
    loading.value = false
  }
}

watch(() => route.params.id, load, { immediate: true })

/** 复制 Stripe 编号，用来在 Stripe 后台搜索。浏览器只在 https 或 localhost 下允许写剪贴板 */
async function copy(value: string) {
  try {
    await navigator.clipboard.writeText(value)
    ElMessage.success('已复制')
  } catch {
    ElMessage.error('浏览器不允许复制，请手动选中编号')
  }
}

/** 从列表进来就返回列表（保留筛选和页码）；直接打开链接时去列表 */
function back() {
  if (window.history.state?.back) {
    router.back()
  } else {
    router.push({ name: 'admin' })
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

    <template v-if="detail">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="订单号">{{ detail.order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="用户 ID">{{ detail.userId }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusTagType(detail.order.status)">
            {{ statusLabel(detail.order.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="总价">
          <strong>{{ formatMoney(detail.order.totalAmount, detail.order.currency) }}</strong>
        </el-descriptions-item>
        <el-descriptions-item label="下单时间">
          {{ formatDateTime(detail.order.createdAt) }}
        </el-descriptions-item>
        <el-descriptions-item label="付款时间">
          {{ formatDateTime(detail.order.paidAt) }}
        </el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">
          {{ detail.order.note ?? '—' }}
        </el-descriptions-item>
      </el-descriptions>

      <h3 class="section">商品明细</h3>
      <el-table :data="detail.order.items" row-key="productId">
        <el-table-column prop="productName" label="商品" min-width="220" />
        <el-table-column label="单价" width="140">
          <template #default="{ row }">
            {{ formatMoney(row.unitPrice, detail.order.currency) }}
          </template>
        </el-table-column>
        <el-table-column prop="quantity" label="数量" width="100" />
        <el-table-column label="小计" width="140">
          <template #default="{ row }">
            {{ formatMoney(row.lineAmount, detail.order.currency) }}
          </template>
        </el-table-column>
      </el-table>

      <h3 class="section">支付记录</h3>
      <el-table :data="detail.payments" row-key="id" empty-text="还没有发起过支付">
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="paymentStatusTagType(row.status)">
              {{ paymentStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="110">
          <template #default="{ row }">{{ formatMoney(row.amount, row.currency) }}</template>
        </el-table-column>
        <el-table-column label="Stripe 支付页编号" min-width="220">
          <template #default="{ row }">
            <div v-if="row.stripeSessionId" class="stripe-id">
              <span :title="row.stripeSessionId">{{ row.stripeSessionId }}</span>
              <el-button link type="primary" @click="copy(row.stripeSessionId)">复制</el-button>
            </div>
            <template v-else>—</template>
          </template>
        </el-table-column>
        <el-table-column label="Stripe 付款编号" min-width="220">
          <template #default="{ row }">
            <div v-if="row.paymentIntentId" class="stripe-id">
              <span :title="row.paymentIntentId">{{ row.paymentIntentId }}</span>
              <el-button link type="primary" @click="copy(row.paymentIntentId)">复制</el-button>
            </div>
            <template v-else>—</template>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="支付页过期时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.expiresAt) }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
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
/* 编号很长：显示省略号，复制按钮始终可见 */
.stripe-id {
  display: flex;
  align-items: center;
  gap: 8px;
}
.stripe-id span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
