/**
 * 模块职责：业务数据表格（Excel / CSV）导入导出的数据访问层（对应后端 /api/data）。
 *
 * 支持实体：users / centers / merchants / products
 */

export function createDataTransferApi(http) {
  return {
    /** 导出指定实体的 Excel (.xlsx) 文件 */
    exportExcel(entity) {
      return http.download(`/data/export/excel/${encodeURIComponent(entity)}`)
    },

    /** 导入指定实体的 Excel (.xlsx) 文件 */
    importExcel(entity, file) {
      const formData = new FormData()
      formData.append('file', file)
      return http.post(`/data/import/excel/${encodeURIComponent(entity)}`, formData)
    },

    /** 导出指定实体的 CSV (.csv) 文件 */
    exportCsv(entity) {
      return http.download(`/data/export/csv/${encodeURIComponent(entity)}`)
    },

    /** 导入指定实体的 CSV (.csv) 文件 */
    importCsv(entity, file) {
      const formData = new FormData()
      formData.append('file', file)
      return http.post(`/data/import/csv/${encodeURIComponent(entity)}`, formData)
    },
  }
}
