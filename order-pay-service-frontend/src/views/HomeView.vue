<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'

/** 首页占位（F1 / R7）。F2 会替换成商品列表和下单 */
const auth = useAuthStore()
</script>

<template>
  <el-card>
    <h2>欢迎，{{ auth.user?.email }}</h2>
    <p>商品列表和下单将在下一步（F2）实现。</p>
  </el-card>
</template>
