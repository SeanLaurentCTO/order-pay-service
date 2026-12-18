<script setup lang="ts">
import { RouterView } from 'vue-router'
</script>

<template>
  <!-- 页面内容全部由路由决定：登录页、注册页直接显示，其余页面套在 AppLayout 里 -->
  <RouterView />
</template>
