/**
 * 模块职责：用户实体的页面元数据（表格列 / 表单字段 / 筛选项 / 默认值 / 提交前清洗）。
 *
 * 使用方式：
 *   <CrudPage :schema="userSchema" :api="services.users" />
 *
 * 说明：编辑用户时若密码留空表示“不修改密码”，因此提供 beforeSubmit 钩子清洗空密码字段；
 *      该规则属于用户实体的数据语义，放在 schema 中由通用页面调用，避免污染通用组件。
 */

import {
  ROLE_OPTIONS,
  ROLE_TAG_MAP,
  USER_STATUS_OPTIONS,
  USER_STATUS_TAG_MAP,
} from '../shared/enums.js'
import { formatDateTime } from '../../utils/formatters.js'

export const userSchema = {
  key: 'users',
  title: '用户管理',
  subtitle: '维护管理员、顾客、配送员与商家账号，配送员会参与运力分配。',
  rowKey: 'id',
  searchKeys: ['username', 'phone', 'address', 'signature'],
  searchPlaceholder: '搜索用户名 / 手机号 / 地址',
  filters: [
    { prop: 'role', label: '角色', options: ROLE_OPTIONS },
    { prop: 'status', label: '状态', options: USER_STATUS_OPTIONS },
  ],
  columns: [
    { prop: 'id', label: 'ID', width: 60 },
    { prop: 'username', label: '用户名', minWidth: 110 },
    { prop: 'phone', label: '手机号', width: 115 },
    { prop: 'role', label: '角色', width: 90, tagMap: ROLE_TAG_MAP },
    { prop: 'address', label: '默认地址', minWidth: 160, showOverflowTooltip: true },
    { prop: 'status', label: '状态', width: 85, tagMap: USER_STATUS_TAG_MAP },
    {
      prop: 'lastLoginTime',
      label: '最后登录',
      width: 160,
      formatter: (row) => formatDateTime(row.lastLoginTime),
    },
  ],
  fields: [
    { prop: 'username', label: '用户名', type: 'input', required: true },
    {
      prop: 'password',
      label: '密码',
      type: 'password',
      placeholder: '编辑时留空表示不修改密码',
      span: 24,
    },
    { prop: 'phone', label: '手机号', type: 'input', required: true },
    { prop: 'role', label: '角色', type: 'select', options: ROLE_OPTIONS },
    { prop: 'merchantId', label: '关联商家 ID（商家账号选填）', type: 'number', min: 1 },
    { prop: 'address', label: '默认收货地址', type: 'input', span: 24 },
    { prop: 'coordX', label: '路网 X 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'coordY', label: '路网 Y 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'signature', label: '个性签名', type: 'textarea', span: 24 },
    { prop: 'status', label: '账号状态', type: 'select', options: USER_STATUS_OPTIONS },
  ],
  defaults: {
    username: '',
    password: '',
    phone: '',
    role: 'CUSTOMER',
    merchantId: null,
    address: '',
    coordX: 0,
    coordY: 0,
    signature: '',
    status: 1,
  },
  /**
   * 提交前清洗：编辑态下密码为空时不提交该字段（后端 updateById 会跳过 null 字段）。
   * @param {object} payload 表单值
   * @param {object|null} editingRow 当前编辑行（新增时为 null）
   */
  beforeSubmit(payload, editingRow) {
    if (editingRow && !payload.password) {
      const { password, ...rest } = payload
      return rest
    }
    return payload
  },
}
