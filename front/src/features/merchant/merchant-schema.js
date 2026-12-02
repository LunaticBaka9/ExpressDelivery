/**
 * 模块职责：商家实体的页面元数据（表格列 / 表单字段 / 筛选项 / 默认值）。
 *
 * 使用方式：
 *   <CrudPage :schema="merchantSchema" :api="services.merchants" />
 *
 * 说明：商家的坐标与优先级会直接参与规划场景生成（见 domain/plan/site-factory.js），
 *      但该业务规则不写在 schema 中，保持元数据与逻辑分离。
 */

import {
  MERCHANT_STATUS_OPTIONS,
  MERCHANT_STATUS_TAG_MAP,
  PRIORITY_OPTIONS,
  PRIORITY_TAG_MAP,
} from '../shared/enums.js'
import { formatCoordinate } from '../../utils/formatters.js'

export const merchantSchema = {
  key: 'merchants',
  title: '商家管理',
  subtitle: '维护配送点信息、坐标与优先级；规划时商家会转换为配送站点。',
  rowKey: 'id',
  searchKeys: ['name', 'contactName', 'contactPhone', 'address'],
  searchPlaceholder: '搜索商家 / 联系人 / 电话 / 地址',
  filters: [
    { prop: 'status', label: '营业状态', options: MERCHANT_STATUS_OPTIONS },
    { prop: 'priorityLevel', label: '优先级', options: PRIORITY_OPTIONS },
  ],
  columns: [
    { prop: 'id', label: 'ID', width: 60 },
    { prop: 'name', label: '商家名称', minWidth: 130 },
    { prop: 'centerId', label: '所属中心', width: 85 },
    { prop: 'contactName', label: '联系人', width: 80 },
    { prop: 'contactPhone', label: '联系电话', width: 115 },
    { prop: 'address', label: '地址', minWidth: 120, showOverflowTooltip: true },
    {
      prop: 'coord',
      label: '坐标',
      width: 100,
      formatter: (row) => formatCoordinate(row.coordX, row.coordY),
    },
    { prop: 'priorityLevel', label: '优先级', width: 85, tagMap: PRIORITY_TAG_MAP },
    { prop: 'businessHours', label: '营业时间', width: 105 },
    { prop: 'status', label: '状态', width: 85, tagMap: MERCHANT_STATUS_TAG_MAP },
  ],
  fields: [
    { prop: 'centerId', label: '所属中心 ID', type: 'number', min: 1 },
    { prop: 'name', label: '商家名称', type: 'input', required: true },
    { prop: 'contactName', label: '联系人', type: 'input' },
    { prop: 'contactPhone', label: '联系电话', type: 'input', required: true },
    { prop: 'address', label: '详细地址', type: 'input', required: true, span: 24 },
    { prop: 'coordX', label: '路网 X 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'coordY', label: '路网 Y 坐标', type: 'number', min: 0, step: 0.5 },
    { prop: 'priorityLevel', label: '优先级', type: 'select', options: PRIORITY_OPTIONS },
    { prop: 'businessHours', label: '营业时间段', type: 'input', placeholder: '08:00-21:00' },
    { prop: 'status', label: '营业状态', type: 'select', options: MERCHANT_STATUS_OPTIONS },
  ],
  defaults: {
    centerId: null,
    name: '',
    contactName: '',
    contactPhone: '',
    address: '',
    coordX: 0,
    coordY: 0,
    priorityLevel: 1,
    businessHours: '08:00-21:00',
    status: 1,
  },
}
