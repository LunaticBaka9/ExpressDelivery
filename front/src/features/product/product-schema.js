/**
 * 模块职责：商品实体的页面元数据（表格列 / 表单字段 / 筛选项 / 默认值）。
 *
 * 使用方式：
 *   <CrudPage :schema="productSchema" :api="services.products" />
 *
 * 说明：商品重量/体积是车辆载重约束的原始数据来源，但换算规则由规划领域层负责，
 *      此处只声明字段如何录入与展示。
 */

import {
  PRIORITY_OPTIONS,
  PRIORITY_TAG_MAP,
  PRODUCT_STATUS_OPTIONS,
  PRODUCT_STATUS_TAG_MAP,
} from '../shared/enums.js'
import { formatNumber } from '../../utils/formatters.js'

export const productSchema = {
  key: 'products',
  title: '商品管理',
  subtitle: '维护商品分类、重量、体积与库存，为配送需求与载重约束提供数据。',
  rowKey: 'id',
  searchKeys: ['name', 'category', 'description'],
  searchPlaceholder: '搜索商品 / 分类 / 描述',
  filters: [
    { prop: 'status', label: '上架状态', options: PRODUCT_STATUS_OPTIONS },
    { prop: 'priorityLevel', label: '优先级', options: PRIORITY_OPTIONS },
  ],
  columns: [
    { prop: 'id', label: 'ID', width: 60 },
    { prop: 'name', label: '商品名称', minWidth: 135 },
    { prop: 'category', label: '分类', width: 80 },
    { prop: 'merchantId', label: '商家 ID', width: 80 },
    {
      prop: 'price',
      label: '单价(元)',
      width: 90,
      align: 'right',
      formatter: (row) => formatNumber(row.price, 2),
    },
    {
      prop: 'weight',
      label: '重量(kg)',
      width: 90,
      align: 'right',
      formatter: (row) => formatNumber(row.weight, 2),
    },
    {
      prop: 'volume',
      label: '体积(m³)',
      width: 90,
      align: 'right',
      formatter: (row) => formatNumber(row.volume, 3),
    },
    { prop: 'stock', label: '库存', width: 80, align: 'right' },
    { prop: 'priorityLevel', label: '优先级', width: 85, tagMap: PRIORITY_TAG_MAP },
    { prop: 'status', label: '状态', width: 85, tagMap: PRODUCT_STATUS_TAG_MAP },
  ],
  fields: [
    { prop: 'merchantId', label: '所属商家 ID', type: 'number', required: true, min: 1 },
    { prop: 'name', label: '商品名称', type: 'input', required: true },
    { prop: 'category', label: '商品分类', type: 'input', placeholder: '生鲜 / 日用 / 数码 / 医药' },
    { prop: 'price', label: '商品单价(元)', type: 'number', min: 0, precision: 2 },
    { prop: 'weight', label: '单件重量(kg)', type: 'number', min: 0, precision: 2, step: 0.1 },
    { prop: 'volume', label: '单件体积(m³)', type: 'number', min: 0, precision: 3, step: 0.01 },
    { prop: 'stock', label: '库存数量', type: 'number', min: 0 },
    { prop: 'priorityLevel', label: '配送优先级', type: 'select', options: PRIORITY_OPTIONS },
    { prop: 'description', label: '商品描述', type: 'textarea', span: 24 },
    { prop: 'status', label: '上架状态', type: 'select', options: PRODUCT_STATUS_OPTIONS },
  ],
  defaults: {
    merchantId: null,
    name: '',
    category: '日用',
    price: 0,
    weight: 0.5,
    volume: 0.01,
    stock: 0,
    priorityLevel: 1,
    description: '',
    status: 1,
  },
}
