/**
 * 模块职责：封装认证与个人中心相关接口（登录、注册、登出、个人资料查询与修改）。
 *
 * 使用方式：
 *   const authApi = createAuthApi(httpClient)
 *   await authApi.login({ username, password })
 */

export function createAuthApi(http) {
    return {
        login(credentials) {
            return http.post("/auth/login", credentials);
        },
        register(payload) {
            return http.post("/auth/register", payload);
        },
        logout() {
            return http.post("/auth/logout");
        },
        me() {
            return http.get("/auth/me");
        },
        updateProfile(payload) {
            return http.put("/auth/profile", payload);
        },
    };
}
