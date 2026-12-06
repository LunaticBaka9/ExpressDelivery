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
          面向小规模城市配送网络的智能路径规划、约束推理与多角色调度管理系统。
        </p>

        <div class="auth-feature-list">
          <div class="auth-feature-item">
            <span class="auth-feature-code">01</span>
            <div>
              <strong>核心数据结构驱动</strong>
              <p>带权邻接表图、二叉最大堆、动态扩容哈希表与双向轨迹链表</p>
            </div>
          </div>
          <div class="auth-feature-item">
            <span class="auth-feature-code">02</span>
            <div>
              <strong>智能优化与拥堵预测</strong>
              <p>集成 Dijkstra / A* 搜索、GA / SA 优化、规则推理与随机森林预测</p>
            </div>
          </div>
          <div class="auth-feature-item">
            <span class="auth-feature-code">03</span>
            <div>
              <strong>多角色协同与数据持久化</strong>
              <p>管理员、合作商家与配送员分级权限，支持混合持久化与表格导入导出</p>
            </div>
          </div>
        </div>
      </div>

      <footer class="auth-brand-panel__footer">
        <span>Vue 3 + Vue Router (History) + Spring Boot + FastAPI</span>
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
