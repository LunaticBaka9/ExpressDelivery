<!--
  模块职责：用户登录页面（直角风格，支持角色演示账号快捷填充与登录后自动回跳）。
  使用方式：由路由 /login 在 AuthLayout 下渲染。
-->
<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { useAuth } from '../composables/use-auth.js'
import { getRoleHomePath, isRouteAllowedForRole } from '../app/routes.js'

const route = useRoute()
const router = useRouter()
const { login, role } = useAuth()

const formRef = ref(null)
const submitting = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  password: '',
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const demoAccounts = [
  { label: '管理员', username: 'admin', password: '123456' },
  { label: '合作商家', username: 'merchant_fresh', password: '123456' },
  { label: '配送员', username: 'courier_01', password: '123456' },
  { label: '普通用户', username: 'test', password: 'test' },
]

function fillDemo(account) {
  form.username = account.username
  form.password = account.password
  errorMessage.value = ''
}

async function handleSubmit() {
  errorMessage.value = ''
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const res = await login({
      username: form.username.trim(),
      password: form.password,
    })
    ElMessage.success(`欢迎回来，${res?.user?.username || form.username}`)
    const candidate = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : getRoleHomePath(role.value)
    const resolved = router.resolve(candidate)
    const guestTarget = resolved.matched.some((record) => record.meta?.guestOnly)
    const redirect = !guestTarget && isRouteAllowedForRole(resolved, role.value)
      ? candidate
      : getRoleHomePath(role.value)
    router.replace(redirect)
  } catch (err) {
    errorMessage.value = err?.message || '登录失败，请检查用户名与密码'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth-card">
    <div class="auth-card__header">
      <h2>账号登录</h2>
      <p>请输入系统账号登录快递配送服务管理系统</p>
    </div>

    <el-alert
      v-if="errorMessage"
      :title="errorMessage"
      type="error"
      show-icon
      :closable="false"
      class="auth-alert"
    />

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      size="large"
      @submit.prevent="handleSubmit"
    >
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          placeholder="请输入用户名（如 admin）"
          :prefix-icon="User"
          autocomplete="username"
        />
      </el-form-item>

      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          placeholder="请输入密码"
          :prefix-icon="Lock"
          autocomplete="current-password"
          @keyup.enter="handleSubmit"
        />
      </el-form-item>

      <el-button
        type="primary"
        native-type="submit"
        :loading="submitting"
        class="auth-submit-btn"
      >
        立即登录
      </el-button>
    </el-form>

    <div class="demo-box">
      <span class="demo-box__label">本地课程演示账号（点击自动填充）：</span>
      <div class="demo-box__actions">
        <el-button
          v-for="item in demoAccounts"
          :key="item.username"
          size="small"
          plain
          @click="fillDemo(item)"
        >
          {{ item.label }}
        </el-button>
      </div>
    </div>

    <div class="auth-card__footer">
      <span>还没有账号？</span>
      <router-link to="/register" class="auth-link">前往注册</router-link>
    </div>
  </div>
</template>

<style scoped>
.auth-card {
  padding: 34px 32px 28px;
  background: #ffffff;
  border: 1px solid #d7dfec;
  border-top: 3px solid #2563eb;
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.06);
  border-radius: 0;
}

.auth-card__header {
  margin-bottom: 24px;
}

.auth-card__header h2 {
  font-size: 22px;
  font-weight: 700;
  color: var(--app-text-primary);
  margin-bottom: 6px;
}

.auth-card__header p {
  font-size: 13px;
  color: var(--app-text-secondary);
}

.auth-alert {
  margin-bottom: 18px;
}

.auth-submit-btn {
  width: 100%;
  margin-top: 6px;
  font-weight: 600;
  letter-spacing: 1px;
}

.demo-box {
  margin-top: 22px;
  padding: 12px 14px;
  background: #f8fafc;
  border: 1px solid var(--app-border);
  border-radius: 0;
}

.demo-box__label {
  display: block;
  font-size: 12px;
  color: var(--app-text-secondary);
  margin-bottom: 10px;
}

.demo-box__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.auth-card__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px solid var(--app-border);
  font-size: 13px;
  color: var(--app-text-secondary);
}

.auth-link {
  color: #2563eb;
  font-weight: 600;
  text-decoration: none;
}

.auth-link:hover {
  text-decoration: underline;
}
</style>
