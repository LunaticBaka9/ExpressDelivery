<!--
  模块职责：商家管理页——仅注入 schema 与 API 适配器，零业务逻辑。
  使用方式：由路由 /merchants 渲染。
-->
<script setup>
import CrudPage from '../components/crud/CrudPage.vue'
import { merchantSchema } from '../features/merchant/merchant-schema.js'
import { useServices } from '../composables/use-services.js'

const services = useServices()
</script>

<template>
  <CrudPage :schema="merchantSchema" :api="services.merchants" />
</template>
