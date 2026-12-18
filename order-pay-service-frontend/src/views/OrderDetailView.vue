<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { cancelOrder, checkout, getMyOrder, updateOrder } from '@/api/orders'
import { listProducts } from '@/api/products'
import { formatMoney } from '@/utils/money'
import { formatDateTime } from '@/utils/datetime'
import { statusLabel, statusTagType } from '@/utils/order'
import ProductQuantityTable from '@/components/ProductQuantityTable.vue'
import type { OrderResponse, ProductResponse } from '@/types/api'

/**
 * 订单详情（F3 / R4）。待支付的订单可以去支付（F4）、修改和取消（F5）。
 */
const route = useRoute()
const router = useRouter()

const order = ref<OrderResponse | null>(null)
const loading = ref(false)
const paying = ref(false)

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

/**
 * 去支付（F4 / R2）：创建支付页，然后在当前标签页跳转到 Stripe。
 * 是否付款成功不看这里，也不看跳回来的页面，只看 Webhook 更新后的订单状态
 */
async function pay() {
  if (!order.value || paying.value) return
  paying.value = true
  try {
    const result = await checkout(order.value.id)
    // 离开当前页面，所以不用把 paying 改回 false
    window.location.href = result.checkoutUrl
  } catch (error) {
    paying.value = false
    // 409：例如订单刚被 Webhook 改成已支付，或上一笔付款还在处理。提示已由请求层弹出，刷新一下订单
    if (isAxiosError(error) && error.response?.status === 409) {
      await load()
    }
  }
}

// ---------------- F5 / R2、R3：修改订单（决定 D1 = A：对话框） ----------------

const editVisible = ref(false)
const saving = ref(false)
/** 在售商品，第一次打开编辑时加载 */
const products = ref<ProductResponse[]>([])
const quantities = reactive<Record<number, number>>({})
const editNote = ref('')

/** 订单里有、但已经不在售的商品：后端会拒绝下架商品，所以修改后只能移除 */
const removedItems = computed(() =>
  (order.value?.items ?? []).filter((item) => !products.value.some((p) => p.id === item.productId)),
)

const editSelected = computed(() => products.value.filter((p) => (quantities[p.id] ?? 0) > 0))

/** 按商品当前价格预估。修改后的真实总价以后端返回为准 */
const editTotal = computed(() =>
  editSelected.value.reduce((sum, p) => sum + p.price * quantities[p.id]!, 0),
)

/** 用订单的现有内容填充编辑界面：数量按现有明细预填，其他商品为 0 */
function resetEditor(current: OrderResponse) {
  for (const p of products.value) quantities[p.id] = 0
  for (const item of current.items) {
    if (item.productId in quantities) quantities[item.productId] = item.quantity
  }
  editNote.value = current.note ?? ''
}

async function openEdit() {
  if (!order.value) return
  try {
    if (products.value.length === 0) products.value = await listProducts()
  } catch {
    return // 提示已由请求层弹出
  }
  resetEditor(order.value)
  editVisible.value = true
}

async function saveEdit() {
  if (!order.value || saving.value || editSelected.value.length === 0) return
  saving.value = true
  try {
    order.value = await updateOrder(order.value.id, {
      items: editSelected.value.map((p) => ({ productId: p.id, quantity: quantities[p.id]! })),
      note: editNote.value.trim() || undefined,
      version: order.value.version, // 决定 2A：带上打开编辑时读到的版本号
    })
    editVisible.value = false
    ElMessage.success('订单已修改')
  } catch (error) {
    if (isAxiosError(error) && error.response?.status === 409) {
      await handleEditConflict()
    }
    // 其他错误（400 商品下架、502 支付服务不可用等）：提示已由请求层弹出，对话框保持打开
  } finally {
    saving.value = false
  }
}

/**
 * R3（决定 D2 = A）：409 说明订单在打开编辑之后变了（被另一个页面修改、已付款等）。
 * 重新加载最新订单：仍是待支付 → 用最新内容重置编辑界面，请用户确认后再提交；
 * 已不是待支付 → 关闭对话框。绝不拿旧内容重试，那样会覆盖别人的修改
 */
async function handleEditConflict() {
  await load()
  if (order.value?.status === 'PENDING') {
    resetEditor(order.value)
    await ElMessageBox.alert('订单已被修改，已更新为最新内容，请确认后重新提交。', '订单已变化', {
      type: 'warning',
    }).catch(() => {}) // 点右上角关闭也算知道了
  } else {
    editVisible.value = false
  }
}

// ---------------- F5 / R4：取消订单 ----------------

const cancelling = ref(false)

async function cancel() {
  if (!order.value || cancelling.value) return
  try {
    await ElMessageBox.confirm('确定取消这个订单吗？未完成的支付页会同时失效。', '取消订单', {
      type: 'warning',
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
    })
  } catch {
    return // 用户点了"再想想"
  }
  cancelling.value = true
  try {
    order.value = await cancelOrder(order.value.id)
    ElMessage.success('订单已取消')
  } catch (error) {
    // 409：例如用户恰好已经付款。刷新订单，看到最新状态
    if (isAxiosError(error) && error.response?.status === 409) {
      await load()
    }
  } finally {
    cancelling.value = false
  }
}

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
        <!-- 只有待支付的订单可以付款、修改、取消 -->
        <div v-if="order?.status === 'PENDING'" class="actions">
          <el-button :loading="cancelling" @click="cancel">取消订单</el-button>
          <el-button @click="openEdit">修改</el-button>
          <el-button type="primary" :loading="paying" @click="pay">去支付</el-button>
        </div>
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

  <!-- F5 / R2：修改订单。PUT 是整体替换：表格里数量为 0 的商品会从订单中移除 -->
  <el-dialog v-model="editVisible" title="修改订单" width="760px">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="修改后按商品当前价格重新计算；未完成的支付页会失效，需要重新支付。"
    />
    <el-alert
      v-if="removedItems.length > 0"
      class="gap"
      type="warning"
      :closable="false"
      show-icon
      :title="`已下架，修改后将移除：${removedItems.map((i) => i.productName).join('、')}`"
    />
    <ProductQuantityTable v-model="quantities" :products="products" class="gap" />
    <el-input
      v-model="editNote"
      class="gap"
      type="textarea"
      :rows="2"
      maxlength="500"
      show-word-limit
      placeholder="备注（可选）"
    />
    <template #footer>
      <span class="estimate">
        预估总价：<strong>{{ formatMoney(editTotal, order?.currency ?? 'USD') }}</strong>
      </span>
      <el-button @click="editVisible = false">关闭</el-button>
      <!-- 至少要保留一件商品；不想要了就取消订单 -->
      <el-button
        type="primary"
        :loading="saving"
        :disabled="editSelected.length === 0"
        @click="saveEdit"
      >
        保存修改
      </el-button>
    </template>
  </el-dialog>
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
.actions {
  margin-left: auto;
}
.gap {
  margin-top: 12px;
}
.estimate {
  margin-right: 16px;
}
.section {
  margin: 24px 0 12px;
  font-size: 16px;
}
</style>
