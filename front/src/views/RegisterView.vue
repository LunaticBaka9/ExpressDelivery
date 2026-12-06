<!--
  模块职责：用户注册页面（直角风格，支持选择合作商家/配送员/顾客角色，注册成功后自动登录进入工作台）。
  使用方式：由路由 /register 在 AuthLayout 下渲染。
-->
<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location, Lock, Phone, User } from '@element-plus/icons-vue'
import { useAuth } from '../composables/use-auth.js'

const router = useRouter()
const { register } = useAuth()

const formRef = ref(null)
const submitting = ref(false)
const errorMessage = ref('')

const form = reactive({
  username: '',
  phone: '',
  role: 'MERCHANT',
  password: '',
  confirmPassword: '',
  address: '',
  signature: '',
})

const registerRoleOptions = [
  { label: '合作商家 (MERCHANT)', value: 'MERCHANT' },
  { label: '配送员 (COURIER)', value: 'COURIER' },
  { label: '普通顾客 (CUSTOMER)', value: 'CUSTOMER' },
]

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 32, message: '用户名长度需在 3~32 位之间', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1\d{10}$/, message: '请输入有效的 11 位手机号', trigger: 'blur' },
  ],
  role: [{ required: true, message: '请选择账号角色', trigger: 'change' }],
  password: [
    { required: true, message: '请输入登录密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于 6 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
}

async function handleSubmit() {
  errorMessage.value = ''
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await register({
      username: form.username.trim(),
      password: form.password,
      phone: form.phone.trim(),
      role: form.role,
      address: form.address.trim(),
      signature: form.signature.trim(),
    })
    ElMessage.success('注册成功，已自动登录')
    router.replace('/dashboard')
  } catch (err) {
    errorMessage.value = err?.message || '注册失败，请检查输入信息'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth-card">
    <div class="auth-card__header">
      <h2>注册新账号</h2>
      <p>创建合作商家、配送员或顾客账号并接入配送调度系统</p>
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
      @submit.prevent="handleSubmit"
    >
      <div class="form-row">
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="form.username"
            placeholder="3~32 位字母/数字"
            :prefix-icon="User"
          />
        </el-form-item>

        <el-form-item label="手机号" prop="phone">
          <el-input
            v-model="form.phone"
            placeholder="11 位手机号"
            :prefix-icon="Phone"
          />
        </el-form-item>
      </div>

      <el-form-item label="角色类型" prop="role">
        <el-select v-model="form.role" style="width: 100%">
          <el-option
            v-for="opt in registerRoleOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>

      <div class="form-row">
        <el-form-item label="登录密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="至少 6 位密码"
            :prefix-icon="Lock"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            placeholder="再次输入密码"
            :prefix-icon="Lock"
          />
        </el-form-item>
      </div>

      <el-form-item label="默认地址（选填）" prop="address">
        <el-input
          v-model="form.address"
          placeholder="如：北区北大街 12 号"
          :prefix-icon="Location"
        />
      </el-form-item>

      <el-button
        type="primary"
        size="large"
        native-type="submit"
        :loading="submitting"
        class="auth-submit-btn"
      >
        注册并登录
      </el-button>
    </el-form>

    <div class="auth-card__footer">
      <span>已有账号？</span>
      <router-link to="/login" class="auth-link">返回登录</router-link>
    </div>
  </div>
</template>

<style scoped>
.auth-card {
  padding: 30px 30px 24px;
  background: #ffffff;
  border: 1px solid #d7dfec;
  border-top: 3px solid #2563eb;
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.06);
  border-radius: 0;
}

.auth-card__header {
  margin-bottom: 20px;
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
  margin-bottom: 16px;
}

.form-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.auth-submit-btn {
  width: 100%;
  margin-top: 6px;
  font-weight: 600;
  letter-spacing: 1px;
}

.auth-card__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 20px;
  padding-top: 14px;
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

@media (max-width: 560px) {
  .form-row {
    grid-template-columns: 1fr;
    gap: 0;
  }
}
</style>
