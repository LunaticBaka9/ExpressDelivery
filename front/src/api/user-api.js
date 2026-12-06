/**
 * 模块职责：用户资源的数据访问（对应后端 /api/users）。
 *
 * 使用方式：
 *   const userApi = createUserApi(http)
 *   const list = await userApi.list({ role: 'COURIER' })
 *
 * 接口契约：
 *   GET    /users?role=CUSTOMER
 *   GET    /users/{id}
 *   POST   /users
 *   PUT    /users/{id}
 *   DELETE /users/{id}
 */

export function createUserApi(http) {
    return {
        /** @param {{ role?: string }} [params] */
        list(params = {}) {
            return http.get("/users", { params });
        },
        getById(id) {
            return http.get(`/users/${id}`);
        },
        create(payload) {
            return http.post("/users", payload);
        },
        update(id, payload) {
            return http.put(`/users/${id}`, payload);
        },
        remove(id) {
            return http.delete(`/users/${id}`);
        },
    };
}
