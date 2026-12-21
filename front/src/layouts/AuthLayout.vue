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
        <h1 class="auth-title">快送智配路径规划平台</h1>
        <p class="auth-desc">
          面向同城快递与区域配送网点的路线调度、运力管理与协同运营平台。
        </p>

        <div class="auth-feature-list">
          <div class="auth-feature-item">
            <span class="auth-feature-code">01</span>
            <div>
              <strong>网点与路网管理</strong>
              <p>统一维护配送中心、合作商家、商品库存及道路通车状态</p>
            </div>
          </div>
          <div class="auth-feature-item">
            <span class="auth-feature-code">02</span>
            <div>
              <strong>配送调度与路线规划</strong>
              <p>综合车辆载重、配送时段、优先级与路况评估，生成高效配送方案</p>
            </div>
          </div>
          <div class="auth-feature-item">
            <span class="auth-feature-code">03</span>
            <div>
              <strong>多角色协同与数据管理</strong>
              <p>支持管理员、合作商家与配送员分级权限，提供 Excel 表格批量导入导出</p>
            </div>
          </div>
        </div>
      </div>

      <footer class="auth-brand-panel__footer">
        <span>快送智配 · 城市配送调度管理平台</span>
      </footer>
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
  justify-content: space-between;
  padding: 48px 52px;
  color: #e2e8f0;
  background: linear-gradient(160deg, #0f172a 0%, #16223d 55%, #0c1324 100%);
  border-right: 1px solid #243252;
}

.auth-brand-panel__inner {
  max-width: 460px;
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
  margin-bottom: 36px;
}

.auth-feature-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.auth-feature-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 16px;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(148, 163, 184, 0.2);
  border-left: 3px solid #3b82f6;
  border-radius: 0;
}

.auth-feature-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 13px;
  font-weight: 700;
  color: #60a5fa;
  padding-top: 2px;
}

.auth-feature-item strong {
  display: block;
  font-size: 14px;
  color: #f8fafc;
  margin-bottom: 4px;
}

.auth-feature-item p {
  font-size: 12.5px;
  line-height: 1.55;
  color: #94a3b8;
}

.auth-brand-panel__footer {
  padding-top: 24px;
  font-size: 12px;
  color: #64748b;
  border-top: 1px solid rgba(148, 163, 184, 0.16);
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
