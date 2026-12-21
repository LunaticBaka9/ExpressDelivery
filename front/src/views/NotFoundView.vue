<!--
  模块职责：404 页面——路由未匹配时的兜底展示。
  使用方式：由路由通配项 /:pathMatch(.*)* 渲染。
-->
<script setup>
import { useRouter } from 'vue-router'
import { useAuth } from '../composables/use-auth.js'
import { getRoleHomePath } from '../app/routes.js'

const router = useRouter()
const { role } = useAuth()
</script>

<template>
  <div class="not-found">
    <el-result icon="warning" title="404" sub-title="页面不存在或已被移除">
      <template #extra>
        <el-button type="primary" @click="router.push(getRoleHomePath(role))">返回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.not-found {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 60vh;
}
</style>
