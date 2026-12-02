<!--
  模块职责：配送中心管理页——仅注入 schema 与 API 适配器，零业务逻辑。
  使用方式：由路由 /centers 渲染。
-->
<script setup>
import CrudPage from '../components/crud/CrudPage.vue'
import { centerSchema } from '../features/center/center-schema.js'
import { useServices } from '../composables/use-services.js'

const services = useServices()
</script>

<template>
  <CrudPage :schema="centerSchema" :api="services.centers" />
</template>
