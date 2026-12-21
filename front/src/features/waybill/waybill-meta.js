/**
 * 运单状态、物流事件、筛选和可执行操作的单一元数据来源。
 * 操作可见性与后端角色、状态约束保持一致；后端仍是最终权限与状态校验边界。
 */

export const WAYBILL_STATUS_OPTIONS = [
  { label: '待发货', value: 'PENDING_SHIPMENT' },
  { label: '运输中', value: 'IN_TRANSIT' },
  { label: '已到目的站', value: 'ARRIVED' },
  { label: '派送中', value: 'OUT_FOR_DELIVERY' },
  { label: '已签收', value: 'DELIVERED' },
  { label: '已取消', value: 'CANCELLED' },
]

export const WAYBILL_STATUS_TAG_MAP = {
  PENDING_SHIPMENT: { text: '待发货', type: 'info' },
  IN_TRANSIT: { text: '运输中', type: 'primary' },
  ARRIVED: { text: '已到目的站', type: 'warning' },
  OUT_FOR_DELIVERY: { text: '派送中', type: 'warning' },
  DELIVERED: { text: '已签收', type: 'success' },
  CANCELLED: { text: '已取消', type: 'danger' },
}

export const TRACKING_EVENT_TAG_MAP = {
  CREATED: { text: '运单创建', type: 'primary' },
  ASSIGNED: { text: '分配配送员', type: 'primary' },
  SHIPPED: { text: '确认发货', type: 'primary' },
  ARRIVED: { text: '到站登记', type: 'warning' },
  OUT_FOR_DELIVERY: { text: '开始派送', type: 'warning' },
  DELIVERED: { text: '确认签收', type: 'success' },
  CANCELLED: { text: '运单取消', type: 'danger' },
}

const ACTION_DEFINITIONS = {
  assign: { key: 'assign', label: '分配配送员', type: 'primary' },
  ship: { key: 'ship', label: '确认发货', type: 'primary' },
  arrive: { key: 'arrive', label: '到站登记', type: 'primary' },
  outForDelivery: { key: 'outForDelivery', label: '开始派送', type: 'warning' },
  deliver: { key: 'deliver', label: '确认签收', type: 'success' },
  cancel: { key: 'cancel', label: '取消运单', type: 'danger' },
}

function hasRole(role, roles) {
  return roles.includes(role)
}

/** 返回当前角色和状态下真实可执行的行操作。 */
export function getWaybillActions(waybill, role) {
  if (!waybill) return []
  const status = waybill.status
  const actions = []

  if (
    role === 'ADMIN'
    && ['PENDING_SHIPMENT', 'IN_TRANSIT', 'ARRIVED'].includes(status)
  ) {
    actions.push({
      ...ACTION_DEFINITIONS.assign,
      label: waybill.courierId === null || waybill.courierId === undefined ? '分配配送员' : '改派配送员',
    })
  }
  if (hasRole(role, ['ADMIN', 'MERCHANT']) && status === 'PENDING_SHIPMENT') {
    actions.push(ACTION_DEFINITIONS.ship, ACTION_DEFINITIONS.cancel)
  }
  if (hasRole(role, ['ADMIN', 'COURIER']) && status === 'IN_TRANSIT') {
    actions.push(ACTION_DEFINITIONS.arrive)
  }
  if (
    hasRole(role, ['ADMIN', 'COURIER'])
    && status === 'ARRIVED'
    && waybill.courierId !== null
    && waybill.courierId !== undefined
  ) {
    actions.push(ACTION_DEFINITIONS.outForDelivery)
  }
  if (hasRole(role, ['ADMIN', 'COURIER']) && status === 'OUT_FOR_DELIVERY') {
    actions.push(ACTION_DEFINITIONS.deliver)
  }

  return actions
}

/** 本地关键字、状态与优先级筛选；接口列表仍由后端按当前身份和归属裁剪。 */
export function filterWaybills(rows, { keyword = '', status = '', priority = '' } = {}) {
  const text = String(keyword ?? '').trim().toLowerCase()
  return (Array.isArray(rows) ? rows : []).filter((row) => {
    if (status && row?.status !== status) return false
    if (priority !== '' && row?.priority !== priority) return false
    if (!text) return true
    return [
      row?.waybillNo,
      row?.productName,
      row?.originStationName,
      row?.destinationStationName,
      row?.currentStationName,
      row?.customerId,
      row?.merchantId,
      row?.courierId,
    ].some((value) => String(value ?? '').toLowerCase().includes(text))
  })
}
