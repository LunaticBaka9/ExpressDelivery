<!--
  模块职责：用户管理页——仅注入 schema 与 API 适配器，零业务逻辑。
  使用方式：由路由 /users 渲染。
-->
<script setup>
import CrudPage from '../components/crud/CrudPage.vue'
import { userSchema } from '../features/user/user-schema.js'
import { useServices } from '../composables/use-services.js'

const services = useServices()
</script>

<template>
  <CrudPage :schema="userSchema" :api="services.users" />
</template>
