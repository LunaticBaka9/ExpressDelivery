/**
 * 模块职责：商品资源的数据访问（对应后端 /api/products）。
 *
 * 使用方式：
 *   const productApi = createProductApi(http)
 *   const list = await productApi.list({ merchantId: 2 })
 *
 * 接口契约：
 *   GET    /products?merchantId=1&category=生鲜
 *   GET    /products/{id}
 *   POST   /products
 *   PUT    /products/{id}
 *   DELETE /products/{id}
 */

export function createProductApi(http) {
    return {
        /** @param {{ merchantId?: number, category?: string }} [params] */
        list(params = {}) {
            return http.get("/products", { params });
        },
        getById(id) {
            return http.get(`/products/${id}`);
        },
        create(payload) {
            return http.post("/products", payload);
        },
        update(id, payload) {
            return http.put(`/products/${id}`, payload);
        },
        remove(id) {
            return http.delete(`/products/${id}`);
        },
    };
}
