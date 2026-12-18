<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

/** 注册页（F1 / R6）：成功后自动登录并进入首页 */
const auth = useAuthStore()
const router = useRouter()

const formRef = ref<FormInstance>()
const form = reactive({ email: '', password: '' })
const loading = ref(false)

// 和后端 RegisterRequest 的校验规则一致：@Email @Size(max=254)、@Size(min=8, max=72)。
// 前端先检查是为了体验，后端仍然会再检查一次
const rules: FormRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
    { max: 254, message: '邮箱最长 254 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 72, message: '密码长度为 8 到 72 个字符', trigger: 'blur' },
  ],
}

async function submit() {
  if (!(await formRef.value?.validate().catch(() => false))) return
  loading.value = true
  try {
    await auth.register({ email: form.email.trim(), password: form.password })
    router.replace({ name: 'home' })
  } catch {
    // 错误提示已由请求层统一弹出，例如邮箱已被注册（409）
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card">
      <template #header>
        <h2>注册账号</h2>
      </template>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码（8 到 72 个字符）" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            autocomplete="new-password"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="full" @click="submit">
          注册并登录
        </el-button>
      </el-form>
      <p class="switch">已有账号？<RouterLink to="/login">登录</RouterLink></p>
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
