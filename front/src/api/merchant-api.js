/**
 * 模块职责：商家资源的数据访问（对应后端 /api/merchants）。
 *
 * 使用方式：
 *   const merchantApi = createMerchantApi(http)
 *   const list = await merchantApi.list({ centerId: 1 })
 *
 * 接口契约：
 *   GET    /merchants?centerId=1
 *   GET    /merchants/{id}
 *   POST   /merchants
 *   PUT    /merchants/{id}
 *   DELETE /merchants/{id}
 */

export function createMerchantApi(http) {
    return {
        /** @param {{ centerId?: number }} [params] */
        list(params = {}) {
            return http.get("/merchants", { params });
        },
        getById(id) {
            return http.get(`/merchants/${id}`);
        },
        create(payload) {
            return http.post("/merchants", payload);
        },
        update(id, payload) {
            return http.put(`/merchants/${id}`, payload);
        },
        remove(id) {
            return http.delete(`/merchants/${id}`);
        },
    };
}
