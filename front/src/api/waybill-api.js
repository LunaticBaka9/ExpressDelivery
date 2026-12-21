/**
 * 模块职责：运单与物流追踪数据访问（对应后端 /api/waybills）。
 *
 * 所有方法返回已由 http-client 解包的 Result.data；顾客与内部视图使用不同端点，
 * 避免把内部用户、商家、配送员和操作人字段暴露给顾客页面。
 */

function waybillPath(waybillNo) {
  return encodeURIComponent(String(waybillNo ?? '').trim())
}

export function createWaybillApi(http) {
  return {
    /** 顾客：当前用户运单列表（不携带内部关联 ID，轨迹为空数组）。 */
    listMy() {
      return http.get('/waybills/my')
    },
    /** 顾客：本人运单详情。 */
    getMy(waybillNo) {
      return http.get(`/waybills/my/${waybillPath(waybillNo)}`)
    },
    /** 顾客：本人运单轨迹，后端按时间倒序返回。 */
    getMyTracking(waybillNo) {
      return http.get(`/waybills/my/${waybillPath(waybillNo)}/tracking`)
    },

    /** 内部：当前角色可见运单列表。 */
    list() {
      return http.get('/waybills')
    },
    /** 内部：创建、分配和到站表单所需的轻量选项。 */
    getOptions() {
      return http.get('/waybills/options')
    },
    /** 管理员：当前生产运单哈希表的运行指标。 */
    getHashMetrics() {
      return http.get('/waybills/analysis/hash')
    },
    /** 内部：运单详情。 */
    getById(waybillNo) {
      return http.get(`/waybills/${waybillPath(waybillNo)}`)
    },
    /** 内部：运单轨迹；order 仅允许 asc / desc。 */
    getTracking(waybillNo, order = 'asc') {
      return http.get(`/waybills/${waybillPath(waybillNo)}/tracking`, {
        params: { order },
      })
    },

    create(payload) {
      return http.post('/waybills', payload)
    },
    assign(waybillNo, courierId) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/assign`, { courierId })
    },
    ship(waybillNo) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/ship`)
    },
    arrive(waybillNo, payload) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/arrive`, payload)
    },
    outForDelivery(waybillNo) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/out-for-delivery`)
    },
    deliver(waybillNo) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/deliver`)
    },
    cancel(waybillNo) {
      return http.post(`/waybills/${waybillPath(waybillNo)}/cancel`)
    },
  }
}
