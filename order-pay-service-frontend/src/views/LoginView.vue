<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

/** 登录页（F1 / R6） */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const formRef = ref<FormInstance>()
const form = reactive({ email: '', password: '' })
const loading = ref(false)

// 登录只检查"填了没有"；格式规则在注册时检查，避免挡住已有账号
const rules: FormRules = {
  email: [{ required: true, message: '请输入邮箱', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submit() {
  if (!(await formRef.value?.validate().catch(() => false))) return
  loading.value = true
  try {
    await auth.login({ email: form.email.trim(), password: form.password })
    router.replace(safeRedirect(route.query.redirect))
  } catch {
    // 错误提示已由请求层统一弹出
  } finally {
    loading.value = false
  }
}

/**
 * 只接受站内路径作为登录后的跳转目标。
 * 否则别人可以构造 /login?redirect=https://钓鱼网站，让用户登录后被带到外部网站（开放重定向）。
 */
function safeRedirect(value: unknown): string {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//') ? value : '/'
}
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <template #header>
        <h2>登录 Order Pay</h2>
      </template>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            autocomplete="current-password"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="full" @click="submit">登录</el-button>
      </el-form>
      <p class="switch">还没有账号？<RouterLink to="/register">注册</RouterLink></p>
    </el-card>
  </div>
</template>

<style scoped>
.auth-page {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
}
.auth-card {
  width: 380px;
}
.auth-card h2 {
  margin: 0;
  font-size: 20px;
}
.full {
  width: 100%;
}
.switch {
  margin: 16px 0 0;
  text-align: center;
  font-size: 14px;
}
</style>
