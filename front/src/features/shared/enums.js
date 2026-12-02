/**
 * 模块职责：跨实体共享的枚举元数据（状态、优先级、角色的选项与标签映射）。
 *
 * 使用方式：
 *   在 schema 中引用：
 *     import { STATUS_OPTIONS, STATUS_TAG_MAP } from '../shared/enums.js'
 *     fields: [{ prop: 'status', label: '状态', type: 'select', options: STATUS_OPTIONS }]
 *     columns: [{ prop: 'status', label: '状态', tagMap: STATUS_TAG_MAP }]
 *
 * 说明：本文件只有静态数据，不含逻辑；统一在这里维护可避免各页面重复硬编码。
 */

/** 通用启用/停用状态选项（1 启用，0 停用） */
export const STATUS_OPTIONS = [
  { label: '运营中', value: 1 },
  { label: '已停用', value: 0 },
]

/** 通用状态标签映射（配送中心） */
export const STATUS_TAG_MAP = {
  1: { text: '运营中', type: 'success' },
  0: { text: '已停用', type: 'info' },
}

/** 商家营业状态 */
export const MERCHANT_STATUS_OPTIONS = [
  { label: '营业中', value: 1 },
  { label: '休息中', value: 0 },
]
export const MERCHANT_STATUS_TAG_MAP = {
  1: { text: '营业中', type: 'success' },
  0: { text: '休息中', type: 'info' },
}

/** 商品上架状态 */
export const PRODUCT_STATUS_OPTIONS = [
  { label: '已上架', value: 1 },
  { label: '已下架', value: 0 },
]
export const PRODUCT_STATUS_TAG_MAP = {
  1: { text: '已上架', type: 'success' },
  0: { text: '已下架', type: 'info' },
}

/** 用户账号状态 */
export const USER_STATUS_OPTIONS = [
  { label: '正常', value: 1 },
  { label: '已禁用', value: 0 },
]
export const USER_STATUS_TAG_MAP = {
  1: { text: '正常', type: 'success' },
  0: { text: '已禁用', type: 'info' },
}

/** 商家/商品优先级选项（1 普通 / 2 重点 / 3 VIP） */
export const PRIORITY_OPTIONS = [
  { label: '普通', value: 1 },
  { label: '重点', value: 2 },
  { label: 'VIP', value: 3 },
]

/** 优先级标签映射 */
export const PRIORITY_TAG_MAP = {
  1: { text: '普通', type: 'info' },
  2: { text: '重点', type: 'warning' },
  3: { text: 'VIP', type: 'danger' },
}

/** 用户角色选项 */
export const ROLE_OPTIONS = [
  { label: '管理员', value: 'ADMIN' },
  { label: '顾客', value: 'CUSTOMER' },
  { label: '配送员', value: 'COURIER' },
  { label: '商家', value: 'MERCHANT' },
]

/** 用户角色标签映射 */
export const ROLE_TAG_MAP = {
  ADMIN: { text: '管理员', type: 'danger' },
  CUSTOMER: { text: '顾客', type: 'info' },
  COURIER: { text: '配送员', type: 'warning' },
  MERCHANT: { text: '商家', type: 'success' },
}
