/**
 * 模块职责：配送中心资源的数据访问（对应后端 /api/centers）。
 *
 * 使用方式：
 *   const centerApi = createCenterApi(http)
 *   const list = await centerApi.list()             // 配送中心列表
 *   await centerApi.create({ name, address, ... })
 *
 * 依赖：只依赖注入进来的 http 客户端，不关心 axios/环境地址，也不含 UI 与业务规则。
 * 接口契约（后端 Result<T> 已由 http-client 解包）：
 *   GET    /centers?activeOnly=true
 *   GET    /centers/{id}
 *   POST   /centers
 *   PUT    /centers/{id}
 *   DELETE /centers/{id}
 */

export function createCenterApi(http) {
    return {
        /** @param {{ activeOnly?: boolean }} [params] 查询参数 */
        list(params = {}) {
            return http.get("/centers", { params });
        },
        /** @param {number|string} id */
        getById(id) {
            return http.get(`/centers/${id}`);
        },
        /** @param {object} payload 配送中心字段（name/address/coordX/...） */
        create(payload) {
            return http.post("/centers", payload);
        },
        /** @param {number|string} id @param {object} payload */
        update(id, payload) {
            return http.put(`/centers/${id}`, payload);
        },
        /** @param {number|string} id */
        remove(id) {
            return http.delete(`/centers/${id}`);
        },
    };
}
