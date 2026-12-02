<!--
  模块职责：根组件，只挂载主布局；不包含业务逻辑。
  使用方式：由 bootstrapApp() 挂载到 #app。
-->
<script setup>
import AppLayout from './layouts/AppLayout.vue'
</script>

<template>
  <AppLayout />
</template>
