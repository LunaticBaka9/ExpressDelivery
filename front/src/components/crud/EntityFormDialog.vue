<!--
  模块职责：由 schema.fields 驱动的通用新增/编辑表单弹窗。
  使用方式：
    <EntityFormDialog
      v-model="dialogVisible"
      title="新增配送中心"
      :fields="schema.fields"
      :model="dialogModel"
      :loading="saving"
      @submit="handleSubmit"
    />
  说明：
    - 表单状态（form）属于本组件的 UI 局部状态，关闭时销毁；
    - 只做“必填”这一层展示校验，复杂业务校验由领域层负责；
    - 不直接调用接口，提交事件交给父组件。
-->
<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'

const props = defineProps({
  /** 控制显隐（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 弹窗标题 */
  title: { type: String, default: '编辑' },
  /** 字段定义 [{ prop, label, type, required, span, options, min, max, step, precision, placeholder }] */
  fields: { type: Array, required: true },
  /** 初始值（新增时为默认值对象，编辑时为当前行） */
  model: { type: Object, default: () => ({}) },
  /** 提交中状态 */
  loading: { type: Boolean, default: false },
  /** 弹窗宽度 */
  width: { type: String, default: '680px' },
})

const emit = defineEmits(['update:modelValue', 'submit'])

const formRef = ref(null)
const form = reactive({})

/** 由字段声明生成 Element Plus 表单校验规则（仅必填） */
const rules = computed(() => {
  const result = {}
  for (const field of props.fields) {
    if (field.required) {
      result[field.prop] = [
        {
          required: true,
          message: `请填写${field.label}`,
          trigger: field.type === 'select' ? 'change' : 'blur',
        },
      ]
    }
  }
  return result
})

/** 打开弹窗时用入参覆盖表单；关闭时无需处理（下次打开会重新覆盖） */
watch(
  () => props.modelValue,
  async (visible) => {
    if (!visible) return
    for (const key of Object.keys(form)) delete form[key]
    Object.assign(form, JSON.parse(JSON.stringify(props.model ?? {})))
    await nextTick()
    formRef.value?.clearValidate()
  },
  { immediate: true },
)

function close() {
  emit('update:modelValue', false)
}

/** 校验通过后把表单副本抛给父组件（父组件负责调接口与提示） */
async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  emit('submit', { ...form })
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    :width="width"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="132px" label-position="right">
      <el-row :gutter="16">
        <el-col v-for="field in fields" :key="field.prop" :span="field.span || 12">
          <el-form-item :label="field.label" :prop="field.prop">
            <el-select
              v-if="field.type === 'select'"
              v-model="form[field.prop]"
              :placeholder="field.placeholder || `请选择${field.label}`"
              style="width: 100%"
              clearable
            >
              <el-option
                v-for="option in field.options"
                :key="option.value"
                :label="option.label"
                :value="option.value"
              />
            </el-select>

            <el-input-number
              v-else-if="field.type === 'number'"
              v-model="form[field.prop]"
              :min="field.min"
              :max="field.max"
              :step="field.step || 1"
              :precision="field.precision"
              controls-position="right"
              style="width: 100%"
            />

            <el-input
              v-else-if="field.type === 'textarea'"
              v-model="form[field.prop]"
              type="textarea"
              :rows="3"
              :placeholder="field.placeholder"
            />

            <el-input
              v-else
              v-model="form[field.prop]"
              :type="field.type === 'password' ? 'password' : 'text'"
              :show-password="field.type === 'password'"
              :placeholder="field.placeholder"
              clearable
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>
