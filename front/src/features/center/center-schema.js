/**
 * 模块职责：配送中心实体的“页面元数据”——表格列、表单字段、筛选项与提交前清洗。
 *
 * 使用方式：
 *   import { centerSchema } from '../features/center/center-schema.js'
 *   <CrudPage :schema="centerSchema" :api="services.centers" />
 *
 * 说明：这里只描述字段与展示规则（数据），通用 CrudPage 负责渲染，
 *      业务逻辑/数据访问分别在 composable 与 api 层，三者职责分离。
 */

import {
  STATUS_OPTIONS,
  STATUS_TAG_MAP,
} from '../shared/enums.js'
import { formatCoordinate } from '../../utils/formatters.js'

export const centerSchema = {
  key: 'centers',
  title: '配送中心',
  subtitle: '维护配送中心的坐标、仓储容量与运力参数，作为路径规划的起点。',
  rowKey: 'id',
  searchKeys: ['name', 'code', 'address', 'contactPhone'],
  searchPlaceholder: '搜索名称 / 编码 / 地址 / 电话',
  filters: [
    { prop: 'status', label: '状态', options: STATUS_OPTIONS },
  ],
  columns: [
    { prop: 'name', label: '名称', minWidth: 130 },
    { prop: 'code', label: '编码', width: 90 },
    { prop: 'address', label: '地址', minWidth: 140, showOverflowTooltip: true },
    {
      prop: 'coord',
      label: '坐标',
      width: 105,
      formatter: (row) => formatCoordinate(row.coordX, row.coordY),
    },
    { prop: 'maxCapacity', label: '容量(件)', width: 95, align: 'right' },
    { prop: 'vehicleCount', label: '车辆数', width: 80, align: 'right' },
    { prop: 'defaultVehicleLoad', label: '单车载重(kg)', width: 115, align: 'right' },
    {
      prop: 'businessHours',
      label: '营业时间',
      width: 115,
      formatter: (row) => `${row.openTime || '08:00'}-${row.closeTime || '22:00'}`,
    },
    { prop: 'status', label: '状态', width: 90, tagMap: STATUS_TAG_MAP },
  ],
  fields: [
    { prop: 'name', label: '配送中心名称', type: 'input', required: true, placeholder: '如：北京中心仓' },
    { prop: 'code', label: '中心编码', type: 'input', placeholder: '如：DC-01' },
    { prop: 'address', label: '详细地址', type: 'input', required: true, span: 24 },
    { prop: 'coordX', label: '路网 X 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'coordY', label: '路网 Y 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'maxCapacity', label: '仓储容量(件)', type: 'number', min: 0, step: 100 },
    { prop: 'vehicleCount', label: '可用车辆数', type: 'number', min: 0, max: 20 },
    { prop: 'defaultVehicleLoad', label: '单车载重(kg)', type: 'number', min: 1, step: 10 },
    { prop: 'openTime', label: '开始时间', type: 'input', placeholder: '08:00' },
    { prop: 'closeTime', label: '结束时间', type: 'input', placeholder: '22:00' },
    { prop: 'contactPhone', label: '联系电话', type: 'input' },
    { prop: 'status', label: '运营状态', type: 'select', options: STATUS_OPTIONS },
  ],
  defaults: {
    name: '',
    code: '',
    address: '',
    coordX: 0,
    coordY: 0,
    maxCapacity: 1000,
    vehicleCount: 5,
    defaultVehicleLoad: 100,
    openTime: '08:00',
    closeTime: '22:00',
    contactPhone: '',
    status: 1,
  },
}
