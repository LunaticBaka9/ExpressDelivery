/**
 * 模块职责：双向无向道路数据访问（对应后端 /api/roads）。
 */

export function createRoadApi(http) {
  return {
    list(params) {
      return http.get('/roads', { params })
    },
    getById(id) {
      return http.get(`/roads/${id}`)
    },
    history() {
      return http.get('/roads/history')
    },
    create(payload) {
      return http.post('/roads', payload)
    },
    update(id, payload) {
      return http.put(`/roads/${id}`, payload)
    },
    updateStatus(id, status) {
      return http.put(`/roads/${id}/status`, { status })
    },
    undo() {
      return http.post('/roads/undo')
    },
    remove(id) {
      return http.delete(`/roads/${id}`)
    },
  }
}
