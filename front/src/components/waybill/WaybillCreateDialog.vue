<!--
  模块职责：内部新建运单表单；只负责校验和提交事件，不直接访问 API。
-->
<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { PRIORITY_OPTIONS } from '../../features/shared/enums.js'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  options: { type: Object, default: () => ({}) },
  isAdmin: { type: Boolean, default: false },
  optionsLoading: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'submit'])
const formRef = ref(null)
const form = reactive({})

function defaults() {
  return {
    waybillNo: '',
    customerId: null,
    merchantId: null,
    productName: '',
    originStationId: '',
    destinationStationId: '',
    priority: 1,
    weight: 1,
  }
}

const rules = {
  waybillNo: [
    { required: true, whitespace: true, message: '请输入运单号', trigger: 'blur' },
    { max: 40, message: '运单号不能超过 40 个字符', trigger: 'blur' },
  ],
  customerId: [{ required: true, message: '请选择收件用户', trigger: 'change' }],
  merchantId: [{ required: true, message: '请选择所属商家', trigger: 'change' }],
  productName: [
    { required: true, whitespace: true, message: '请输入商品名称', trigger: 'blur' },
    { max: 128, message: '商品名称不能超过 128 个字符', trigger: 'blur' },
  ],
  originStationId: [{ required: true, message: '请选择发货站点', trigger: 'change' }],
  destinationStationId: [
    { required: true, message: '请选择目的站点', trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (value && value === form.originStationId) {
          callback(new Error('发货站点与目的站点不能相同'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
  weight: [
    { required: true, message: '请输入货物重量', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (!(Number(value) > 0)) callback(new Error('货物重量必须大于 0'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

const optionsReady = computed(() => (
  (props.options?.stations?.length ?? 0) >= 2
  && (props.options?.customers?.length ?? 0) > 0
  && (!props.isAdmin || (props.options?.merchants?.length ?? 0) > 0)
))

watch(() => props.modelValue, async (visible) => {
  if (!visible) return
  Object.assign(form, defaults())
  await nextTick()
  formRef.value?.clearValidate()
}, { immediate: true })

function close() {
  emit('update:modelValue', false)
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload = {
    waybillNo: form.waybillNo.trim(),
    customerId: form.customerId,
    productName: form.productName.trim(),
    originStationId: form.originStationId,
    destinationStationId: form.destinationStationId,
    priority: form.priority,
    weight: form.weight,
  }
  if (props.isAdmin) payload.merchantId = form.merchantId
  emit('submit', payload)
}

function stationLabel(station) {
  const type = station.type === 'CENTER' ? '配送中心' : station.type === 'MERCHANT' ? '商家站点' : station.type
  return `${station.name}（${type || '站点'}）`
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    title="新建运单"
    width="720px"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-alert
      v-if="!optionsReady && !optionsLoading"
      type="warning"
      show-icon
      :closable="false"
      title="创建选项尚未完整加载，请先在页面重试选项加载"
      class="create-alert"
    />
    <el-form
      ref="formRef"
      v-loading="optionsLoading"
      :model="form"
      :rules="rules"
      label-width="108px"
    >
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12">
          <el-form-item label="运单号" prop="waybillNo">
            <el-input
              v-model="form.waybillNo"
              maxlength="40"
              placeholder="例如 WB20261221001"
              clearable
            />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="商品名称" prop="productName">
            <el-input v-model="form.productName" maxlength="128" placeholder="请输入商品名称" clearable />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="收件用户" prop="customerId">
            <el-select v-model="form.customerId" filterable placeholder="请选择顾客" style="width: 100%">
              <el-option
                v-for="customer in options.customers ?? []"
                :key="customer.id"
                :label="`${customer.username}（#${customer.id}）`"
                :value="customer.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col v-if="isAdmin" :xs="24" :sm="12">
          <el-form-item label="所属商家" prop="merchantId">
            <el-select v-model="form.merchantId" filterable placeholder="请选择商家" style="width: 100%">
              <el-option
                v-for="merchant in options.merchants ?? []"
                :key="merchant.id"
                :label="`${merchant.name}（#${merchant.id}）`"
                :value="merchant.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="发货站点" prop="originStationId">
            <el-select v-model="form.originStationId" filterable placeholder="请选择发货站点" style="width: 100%">
              <el-option
                v-for="station in options.stations ?? []"
                :key="station.id"
                :label="stationLabel(station)"
                :value="station.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="目的站点" prop="destinationStationId">
            <el-select v-model="form.destinationStationId" filterable placeholder="请选择目的站点" style="width: 100%">
              <el-option
                v-for="station in options.stations ?? []"
                :key="station.id"
                :label="stationLabel(station)"
                :value="station.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="优先级" prop="priority">
            <el-select v-model="form.priority" style="width: 100%">
              <el-option
                v-for="option in PRIORITY_OPTIONS"
                :key="option.value"
                :label="option.label"
                :value="option.value"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="重量（kg）" prop="weight">
            <el-input-number
              v-model="form.weight"
              :min="0.01"
              :precision="2"
              :step="0.5"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button
        type="primary"
        :loading="loading"
        :disabled="!optionsReady || optionsLoading"
        @click="handleSubmit"
      >
        创建运单
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.create-alert {
  margin-bottom: 16px;
}
</style>
