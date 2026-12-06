# 修复 `/api/plan/*` 调用 `algo-service` 返回 422 异常实施方案

## Goal Description

前端调用 `/api/plan/search` 或 `/api/plan/run` 时返回：

```text
系统内部异常: 422 Unprocessable Content: "{"detail":[{"type":"missing","loc":["body"],"msg":"Field required","input":null}]}"
```

### 根因定位结论

> **不是因为测试数据缺失或具体实施未完成**，而是 **Spring Boot 4 `RestClient` 默认底层客户端与 Python `uvicorn` 的 HTTP 协议兼容性 Bug**：
>
> 1. 实测验证：直接用 HTTP/1.1 `curl` 请求 `http://localhost:8000/api/algo/search` 可正常返回 `200 OK`；但经 Spring Boot `/api/plan/search` 转发完全相同的请求体时，稳定触发 FastAPI `422 (input: null)`。
> 2. 通过 `javap` 检查 `spring-web-7.1.0.jar` 中的 `DefaultRestClientBuilder.initRequestFactory()` 确认：`RestClient.builder().build()` 在未显式指定请求工厂时，默认选用 `JdkClientHttpRequestFactory`（底层为 JDK `java.net.http.HttpClient`）。
> 3. `java.net.http.HttpClient` 默认使用 `HttpClient.Version.HTTP_2`，向明文 `http://localhost:8000` 发起 `POST` 时会发送 `Upgrade: h2c` / 流式请求体，导致 `uvicorn`（ASGI HTTP/1.1）未读取到请求体（FastAPI 收到 `body = null`），从而报 `422 Field required`。

本次修复目标：
1. 在 [AlgoClientService.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/AlgoClientService.java) 中显式指定 `SimpleClientHttpRequestFactory`（基于标准 HTTP/1.1，自动缓冲并携带精确 `Content-Length`，同时配置连接/读取超时），彻底消除 `h2c` 升级与空请求体问题；
2. 补充 `RestClientResponseException` 与连接异常捕获，转换为语义清晰的 `BusinessException`，避免将算法服务未启动或参数错误笼统包成 `500 系统内部异常`；
3. 编写基于 JDK 内置 `HttpServer` 的自动化测试，校验真实 HTTP/1.1 请求头、JSON 请求体与响应解析全链路。

---

## User Review Required

> [!IMPORTANT]
> 本次修复仅修改后端 `AlgoClientService` 的 HTTP 客户端配置、异常转换及新增单元测试，**不改变任何前端接口格式、数据库表结构或 `algo-service` 算法契约**。请确认是否按本方案执行修复。

---

## Proposed Changes

### 后端算法客户端层（`backend/`）

#### [MODIFY] [AlgoClientService.java](file:///home/lunaticbaka/Works/课程/大作业/ExpressDelivery/backend/src/main/java/com/lunaticbaka/backend/service/AlgoClientService.java)
- 为 `RestClient.builder()` 显式配置 `SimpleClientHttpRequestFactory`：
  - `setConnectTimeout(Duration.ofSeconds(5))`
  - `setReadTimeout(Duration.ofSeconds(30))`
- 统一抽取 `postForMap(String uri, Map<String, Object> requestBody)` 方法，捕获：
  - `RestClientResponseException` → 抛出 `BusinessException`（透传算法服务状态码与错误详情）
  - `ResourceAccessException` → 抛出 `BusinessException(503, "无法连接算法微服务，请确认 algo-service 已启动")`

核心代码预览：
```java
SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
factory.setConnectTimeout(Duration.ofSeconds(5));
factory.setReadTimeout(Duration.ofSeconds(30));

this.restClient = RestClient.builder()
        .requestFactory(factory)
        .baseUrl(baseUrl)
        .build();
```

#### [NEW] `backend/src/test/java/com/lunaticbaka/backend/service/AlgoClientServiceTest.java`
- 使用 JDK 自带的 `com.sun.net.httpserver.HttpServer` 启动本地临时 HTTP/1.1 服务端：
  - 验证 `searchPath` 与 `runPlan` 发出的请求为标准 `POST`、`Content-Type: application/json`、携带非空 `Content-Length` 且 JSON 请求体完整无丢失；
  - 验证目标服务未启动时抛出 `503` `BusinessException`；
  - 验证目标服务返回 `422` 时抛出明确错误而非模糊的 `500` 内部异常。

---

## Verification Plan

### Automated Tests
1. 运行后端全量单元测试（含新增 `AlgoClientServiceTest`）：
   ```bash
   mvn -o -f backend/pom.xml test -Dtest=DataStructureTest,StorageAndExchangeTest,AuthAndRoleTest,AlgoClientServiceTest
   ```
2. 运行 Python 算法微服务单元测试确认接口契约无误：
   ```bash
   cd algo-service && .venv/bin/python -m pytest -v tests/test_api.py
   ```

### Manual Verification
1. 启动 `algo-service`（`8000` 端口）与在 IDEA 重启 `BackendApplication`（`8080` 端口）；
2. 登录前端后进入「配送规划」页，依次点击「搜索路径」与「运行配送规划」，验证正常返回最短路径及 GA/SA 多车规划路线与收敛图表。
