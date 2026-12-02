<!--
  模块职责：商品管理页——仅注入 schema 与 API 适配器，零业务逻辑。
  使用方式：由路由 /products 渲染。
-->
<script setup>
import CrudPage from '../components/crud/CrudPage.vue'
import { productSchema } from '../features/product/product-schema.js'
import { useServices } from '../composables/use-services.js'

const services = useServices()
</script>

<template>
  <CrudPage :schema="productSchema" :api="services.products" />
</template>
