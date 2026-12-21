<!--
  模块职责：认证模块专属布局（登录 / 注册路由的父级容器），采用直角工业风左右分栏设计。
  使用方式：作为 /login、/register 的路由布局组件由 Vue Router 渲染。
-->
<script setup>
import { Van } from '@element-plus/icons-vue'
</script>

<template>
  <div class="auth-shell">
    <section class="auth-brand-panel">
      <div class="auth-brand-panel__inner">
        <div class="auth-logo">
          <el-icon :size="24"><Van /></el-icon>
        </div>
        <p class="auth-eyebrow">EXPRESS DELIVERY SYSTEM</p>
        <h1 class="auth-title">快递配送服务管理系统</h1>
        <p class="auth-desc">
          用于快递网点管理、配送调度与物流协同。
        </p>
      </div>
    </section>

    <main class="auth-form-panel">
      <div class="auth-form-container">
        <router-view />
      </div>
    </main>
  </div>
</template>

<style scoped>
.auth-shell {
  display: grid;
  grid-template-columns: minmax(380px, 1.05fr) minmax(380px, 1fr);
  min-height: 100vh;
  background: var(--app-bg);
}

.auth-brand-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 48px 52px;
  color: #e2e8f0;
  background: linear-gradient(160deg, #0f172a 0%, #16223d 55%, #0c1324 100%);
  border-right: 1px solid #243252;
}

.auth-brand-panel__inner {
  width: 100%;
  max-width: 460px;
  margin: 0 auto;
}

.auth-logo {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  margin-bottom: 24px;
  color: #fff;
  background: #2563eb;
  border: 1px solid #60a5fa;
  border-radius: 0;
}

.auth-eyebrow {
  font-size: 12px;
  letter-spacing: 2px;
  color: #60a5fa;
  margin-bottom: 10px;
}

.auth-title {
  font-size: 30px;
  font-weight: 700;
  color: #ffffff;
  line-height: 1.25;
  margin-bottom: 14px;
}

.auth-desc {
  font-size: 14px;
  line-height: 1.7;
  color: #94a3b8;
  margin-bottom: 0;
}

.auth-form-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36px 24px;
  background: #f4f6fb;
}

.auth-form-container {
  width: 100%;
  max-width: 460px;
}

@media (max-width: 960px) {
  .auth-shell {
    grid-template-columns: 1fr;
  }
  .auth-brand-panel {
    display: none;
  }
}
</style>
