# hello-service 技术规范（Spec）

| 项 | 值 |
| --- | --- |
| 文档版本 | 1.1.0 |
| 状态 | 已确认；v1.1 扩展登录模块（见附录 A） |
| 创建日期 | 2026-12-23 |
| 技术基线 | Java 8（JDK 8）+ Spring Boot 2.7.x + Maven 3.8+ |
| 交付形态 | 可执行 JAR（本机运行） |

> **版本约束说明**：Spring Boot 2.7 基于 Spring Framework 5，不提供 `org.springframework.http.ProblemDetail`（Spring 6 / Boot 3 引入）；校验注解使用 `javax.validation.*`（非 `jakarta.*`）。因此 RFC 7807 错误响应需自定义 DTO 与全局异常处理器实现，不可依赖 Boot 3 原生能力。

---

## 1. 业务目标

构建一个最小但具备生产级工程规范的 hello-world 微服务，用于演示 **AI 辅助开发流水线** 的完整闭环：需求澄清 → 规格定稿 → 代码实现 → 自动化验证 → 构建产物 → 启动与健康检查 → 回滚。

服务本身无业务数据，仅提供一个可观测、可鉴权、可回归验证的 HTTP 接口，作为后续微服务模板与流水线基线的参照实现。

**成功标准**：
- 契约与错误处理符合本文档定义，MockMvc 测试全部通过
- `mvn clean package` 可产出可执行 JAR，本机启动后健康检查 `UP`
- 单机满足 P99 ≤ 100 ms、≥ 1000 QPS 的性能基线

---

## 2. 功能范围与非目标

### 2.1 功能范围（In Scope）

| 编号 | 能力 | 说明 |
| --- | --- | --- |
| F-01 | 问候接口 | `GET /api/v1/hello`，按 `name` 返回问候语 |
| F-02 | 参数校验 | `name` 缺省默认 `World`；一旦传入则严格校验，失败返回 400 |
| F-03 | 统一错误响应 | RFC 7807 `application/problem+json`，覆盖 4xx/5xx |
| F-04 | API Key 鉴权 | `X-API-Key` 请求头校验，仅 `/actuator/health` 豁免 |
| F-05 | 结构化日志 | JSON 日志 + MDC 注入 `requestId` / `traceId`，敏感头脱敏 |
| F-06 | 健康检查 | Spring Boot Actuator 暴露 `health`、`info` |
| F-07 | 自动化验证 | JUnit 5 + MockMvc 覆盖主流程、校验、鉴权、异常分支 |
| F-08 | 可执行 JAR 部署 | 版本化产物、启动脚本约定、回滚流程 |

### 2.2 非目标（Out of Scope）

- 数据库、消息队列、缓存及任何外部中间件（v1.0.0 基线为**纯无状态服务**；H2 由附录 A 引入）
- 分布式链路追踪（OpenTelemetry / Jaeger / Tempo）——本期仅做日志级 requestId 关联
- JWT / OAuth2 / 用户体系与权限模型（v1.0.0 基线不含；附录 A 引入 Spring Security + Session 基础登录）
- Docker 镜像、Kubernetes 清单、CI/CD 平台配置
- 完整上下文集成测试（`@SpringBootTest`）、契约测试、压测脚本交付
- 国际化、限流、熔断、配置中心、服务注册发现

---

## 3. 接口契约

### 3.1 GET /api/v1/hello

**请求**

| 位置 | 名称 | 必填 | 类型 | 约束 |
| --- | --- | --- | --- | --- |
| Header | `X-API-Key` | 是 | string | 与服务端配置密钥一致，缺失或错误返回 401 |
| Header | `X-Request-Id` | 否 | string | 合法 UUID v4 时透传为 `requestId`，否则由服务端生成 |
| Query | `name` | 否 | string | 不传时默认 `World`；**传入即校验**，正则 `^[A-Za-z0-9\u4e00-\u9fa5]{1,32}$`，不做 trim |

**校验边界**：
- `?name=Alice`、`?name=张三`、`?name=A1`、`?name=`（32 字符）→ 通过
- 不传 `name` → 按 `World` 处理，视为合法
- `?name=`、`?name=%20%20`（空串/纯空白）、`?name=`（33 字符）、`?name=Bob!`、`?name=<script>` → 400

**成功响应（200 OK）**

`Content-Type: application/json;charset=UTF-8`

```json
{
  "message": "Hello, Alice!",
  "name": "Alice",
  "timestamp": "2026-12-23T15:15:48Z",
  "requestId": "7f3c1e2a-9b41-4d0e-8c55-2a6f1e3b9c04"
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `message` | string | 固定模板 `Hello, {name}!` |
| `name` | string | 规范化后的名称（缺省为 `World`），原样回显已校验值 |
| `timestamp` | string | 响应生成时刻，ISO-8601 UTC（`Instant.now().toString()`） |
| `requestId` | string | UUID v4；优先透传请求头 `X-Request-Id`（仅当为合法 UUID 时） |

### 3.2 GET /actuator/health

- **鉴权豁免**，供探针使用
- 200，`Content-Type: application/vnd.spring-boot.actuator.v3+json`，响应 `{"status":"UP"}`
- 无外部依赖，`status` 恒为 `UP`；依赖变更时需同步调整健康指示器
- `info` 端点同属豁免白名单之外（需 API Key），暴露内容仅含应用名与版本

### 3.3 其他端点

- 未匹配路径 → 404 `not-found`（统一 problem+json，禁止 Spring 默认 Whitelabel 页面）
- 非 GET 方法访问 `/api/v1/hello` → 405 `method-not-allowed`（统一 problem+json）

---

## 4. 错误码

所有错误响应统一使用 `application/problem+json`（RFC 7807，附扩展字段 `requestId`、`timestamp`）：

```json
{
  "type": "urn:problem:hello-service:invalid-parameter",
  "title": "Invalid Request Parameter",
  "status": 400,
  "detail": "Parameter 'name' must be 1-32 characters of letters, digits or Chinese characters.",
  "instance": "/api/v1/hello",
  "requestId": "7f3c1e2a-9b41-4d0e-8c55-2a6f1e3b9c04",
  "timestamp": "2026-12-23T15:15:48Z"
}
```

| HTTP | `type` 后缀 | `title` | 触发条件 | `detail` 策略 |
| --- | --- | --- | --- | --- |
| 400 | `invalid-parameter` | Invalid Request Parameter | `name` 校验失败（空串/空白/长度越界/非法字符）；`ConstraintViolationException`、`MethodArgumentTypeMismatchException` | 返回可读字段级提示，不回显原始输入 |
| 401 | `unauthorized` | Unauthorized | 缺失或错误的 `X-API-Key`；未登录访问受保护资源；登录用户名或密码错误 | 固定文案 `Authentication required` / `Invalid username or password` |
| 403 | `forbidden` | Forbidden | CSRF Token 缺失或不匹配；已登录但权限不足 | 固定文案 `Access denied` |
| 404 | `not-found` | Not Found | 路径不存在（`NoHandlerFoundException`） | 固定文案 `Resource not found` |
| 405 | `method-not-allowed` | Method Not Allowed | HTTP 方法不支持（`HttpRequestMethodNotSupportedException`） | 固定文案 `HTTP method not supported` |
| 500 | `internal-server-error` | Internal Server Error | 未捕获异常 | 固定文案 `An unexpected error occurred`；**严禁泄露堆栈、SQL、密钥** |

**实现约束**：
- `type` 采用 `urn:problem:hello-service:<code>`，不依赖外部域名
- `instance` 取请求 URI 路径，不含 query string（避免回显用户输入）
- 统一由 `@RestControllerAdvice` 处理；鉴权失败在 Filter 中直接写出同结构 JSON
- 500 响应由全局异常处理器记录 ERROR 日志（含 `requestId`），响应体不携带异常信息

---

## 5. 数据模型

无数据库、无持久化实体、无表结构。仅定义内存中的不可变 DTO（JDK 8 不使用 `record`）。

### 5.1 HelloResponse

| 字段 | Java 类型 | 序列化名 | 说明 |
| --- | --- | --- | --- |
| `message` | `String` | `message` | 问候语 |
| `name` | `String` | `name` | 规范化名称 |
| `timestamp` | `String` | `timestamp` | ISO-8601 UTC 字符串（JDK 8 直接存 `String` 避免日期序列化时区歧义） |
| `requestId` | `String` | `requestId` | 请求关联 ID |

### 5.2 ProblemResponse

| 字段 | Java 类型 | 说明 |
| --- | --- | --- |
| `type` | `String` | URN 错误类型 |
| `title` | `String` | 错误简述 |
| `status` | `int` | HTTP 状态码 |
| `detail` | `String` | 人类可读详情 |
| `instance` | `String` | 请求路径 |
| `requestId` | `String` | 与成功响应一致 |
| `timestamp` | `String` | ISO-8601 UTC |

### 5.3 配置属性

| 配置项 | 环境变量 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `hello.api-key` | `HELLO_API_KEY` | 无（必填） | 未配置或为空时**启动失败（fail-fast）**，禁止内置默认密钥 |
| `server.port` | `SERVER_PORT` | `8080` | 监听端口 |
| `management.endpoints.web.exposure.include` | — | `health,info` | 仅暴露必要端点 |

---

## 6. 测试策略

### 6.1 技术栈与原则

- JUnit 5 + MockMvc，使用 `@WebMvcTest(HelloController.class)` 切片测试，**不启动完整容器**，秒级反馈
- 通过 `@Import` 加载鉴权 Filter 与全局异常处理器；Service 层使用简单实现或 `@MockBean` 隔离
- 断言覆盖状态码、`Content-Type`、响应 JSON 字段与 problem+json 结构
- 不依赖真实网络端口、不依赖外部中间件

### 6.2 用例矩阵

| 用例 | 场景 | 期望 |
| --- | --- | --- |
| TC-01 | 不传 `name`，携带合法 API Key | 200，`name=World`，`message=Hello, World!` |
| TC-02 | `name=Alice` | 200，`message=Hello, Alice!` |
| TC-03 | `name=张三123`（中文+数字） | 200，原样回显 |
| TC-04 | `name` 恰为 32 个合法字符 | 200，边界通过 |
| TC-05 | 携带合法 `X-Request-Id` | 200，`requestId` 与入参一致 |
| TC-06 | 携带非法 `X-Request-Id` | 200，生成新 UUID v4 |
| TC-07 | `name` 为空串 / 纯空白 | 400 `invalid-parameter`，`application/problem+json` |
| TC-08 | `name` 为 33 字符 | 400 `invalid-parameter` |
| TC-09 | `name` 含符号 / HTML / emoji（如 `<script>`、`Bob!`） | 400 `invalid-parameter`，detail 不回显原始输入 |
| TC-10 | 缺失 / 错误 `X-API-Key` | 401 `unauthorized`，problem+json |
| TC-11 | `GET /actuator/health` 无鉴权头 | 200 `{"status":"UP"}` |
| TC-12 | 未知路径 / POST `/api/v1/hello` | 404 / 405，均为 problem+json |
| TC-13 | Service 层抛出运行时异常 | 500 `internal-server-error`，detail 不含堆栈 |

### 6.3 覆盖与性能验证

- 业务代码行覆盖率目标 ≥ 80%（Controller、Filter、ExceptionHandler、Service）
- 性能目标：**P99 ≤ 100 ms，≥ 1000 QPS**（单机 2C4G，JDK 8，默认 Tomcat 配置）
- 验证方式（不纳入自动化用例，作为流水线人工/可选阶段）：启动 JAR 后使用 `wrk` 或 `k6` 压测，示例：
  `wrk -t4 -c50 -d30s -H "X-API-Key: <key>" "http://localhost:8080/api/v1/hello?name=Bench"`
- 验收命令：`mvn clean test` 与 `mvn clean package` 均须 0 失败

---

## 7. 安全与日志要求

### 7.1 鉴权

- 采用 `OncePerRequestFilter` 实现 `X-API-Key` 校验，密钥取自环境变量 `HELLO_API_KEY`
- 密钥比较使用 `MessageDigest.isEqual(expected.getBytes(UTF_8), actual.getBytes(UTF_8))`（常量时间比较，防时序侧信道）
- 白名单仅 `/actuator/health`；其余路径（含 `/actuator/info`、`/api/v1/hello`）一律校验
- 配置文件只写 `${HELLO_API_KEY}` 占位符，**严禁硬编码密钥或提交到代码仓库**
- 响应不返回 `X-API-Key` 相关回显；401 统一固定文案

### 7.2 请求关联与日志

- Filter 入口生成或透传 `requestId`（UUID v4），与 `traceId` 同值写入 MDC；`finally` 块必须 `MDC.clear()`，防止 Tomcat 线程池复用导致的上下文污染
- 日志格式：JSON（logback + `logstash-logback-encoder`，Boot 2.7 兼容版本），字段包含 `timestamp`、`level`、`logger`、`message`、`requestId`、`traceId`、`method`、`path`、`status`、`durationMs`
- 日志级别：正常请求 INFO 摘要；4xx WARN；5xx ERROR（含异常堆栈）
- 脱敏：不打印 `X-API-Key`、`Authorization`、`Cookie` 等请求头；不记录完整 query string
- 控制台与文件双输出由部署环境决定，默认仅 stdout（便于容器化演进）

### 7.3 输入安全

- `name` 白名单正则校验（字母、数字、中文，1–32 字符），天然阻断 SQL/HTML 特殊字符；响应为 `application/json`，由 Jackson 负责 JSON 转义，无需额外 HTML 转义
- 不在错误详情中回显用户输入，避免反射型 XSS 与日志注入

---

## 8. 部署和回滚方案

### 8.1 构建与启动

```bash
# 构建（产物：target/hello-service-1.0.0.jar）
mvn clean package

# 启动
export HELLO_API_KEY="<configured-secret>"
java -jar target/hello-service-1.0.0.jar --server.port=8080
```

- 运行时仅依赖 JDK 8，无数据库、无中间件、无网络出口
- 端口通过 `--server.port` 或 `SERVER_PORT` 覆盖；日志级别通过 `--logging.level.root=INFO` 调整
- 启动失败快检：`HELLO_API_KEY` 未设置时应用立即退出并输出明确错误

### 8.2 健康检查与冒烟验证

```bash
curl -fsS http://localhost:8080/actuator/health                       # 期望 {"status":"UP"}
curl -fsS -H "X-API-Key: <key>" "http://localhost:8080/api/v1/hello?name=Smoke"
curl -i -H "X-API-Key: <key>" "http://localhost:8080/api/v1/hello?name="   # 期望 400 problem+json
curl -i "http://localhost:8080/api/v1/hello"                          # 期望 401 problem+json
```

### 8.3 发布与回滚

- **版本化产物**：每次构建产出带版本号的 JAR，按 `hello-service-<version>.jar` 归档，保留最近 3 个版本；不使用 `latest` 覆盖式命名
- **发布流程**：构建 → `mvn test` 通过 → 人工/流水线冒烟 → 启动新版本（先占用不同端口验证，再切换流量/端口）→ 健康检查与业务冒烟 → 清理旧进程
- **回滚触发条件**：`/actuator/health` 非 UP、冒烟接口非 200、鉴权或错误格式异常、P99 超出 100 ms 基线
- **回滚步骤**：
  1. 停止当前版本进程（记录 PID，优雅关闭）
  2. 使用上一版本归档 JAR 与**同一份环境变量配置**重启（如故障由配置引起，同时回退 `HELLO_API_KEY` 等环境变量）
  3. 执行 8.2 健康检查与冒烟验证，确认 200 / 400 / 401 行为恢复
- **回滚代价**：服务完全无状态、无数据库与 Schema 变更，**无需数据迁移，RTO < 1 分钟**
- **水平扩展**：因无状态，可直接启动多实例并前置负载均衡；实例间仅需保持 `HELLO_API_KEY` 一致

---

## 附录 A：登录模块扩展（v1.1.0）

### A.1 范围与选型

| 维度 | 方案 |
| --- | --- |
| 数据库 | H2 内存库 `jdbc:h2:mem:hellodb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE`，`schema.sql` + `data.sql` 初始化，JPA `ddl-auto: none` |
| 安全框架 | Spring Security 5.7 + HttpSession + BCrypt（strength 10）+ Cookie CSRF Token（`CookieCsrfTokenRepository.withHttpOnlyFalse()`） |
| 页面 | Vue 3 CDN 单页（`/login.html`、`/index.html`），零构建；`WebConfig` 精确映射静态页，保持 `add-mappings: false` 以维持 404 problem+json |
| 契约共存 | 登录模块与 `X-API-Key` 机制独立；`/actuator/health` 仍免鉴权 |

### A.2 数据模型

`users` 表：`id BIGINT IDENTITY PK`、`username VARCHAR(64) UNIQUE`、`password_hash VARCHAR(255)`、`display_name VARCHAR(64)`、`enabled BOOLEAN`。

默认演示账号 `admin` / `Admin@123`（BCrypt 哈希存于 `data.sql`，生产环境必须替换或移除）。

### A.3 接口契约

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/auth/csrf` | 公开 | 注入 `CsrfToken` 触发写入 `XSRF-TOKEN` Cookie（Security 5.7 对 GET 不主动写 Cookie） |
| POST | `/api/auth/login` | CSRF | 请求 `{"username":"...","password":"..."}`；200 响应 `{username, displayName, message, requestId, timestamp}`；错误 400 / 401 |
| GET | `/api/auth/me` | Session | 200 返回当前登录用户 `LoginResponse` |
| POST | `/api/auth/logout` | Session + CSRF | 200 `{"message":"Logged out", ...}`，Session 立即失效 |
| GET | `/login.html` | 公开 | Vue 3 登录页 |
| GET | `/index.html` | Session | Vue 3 首页；未登录返回 401 problem+json，前端跳转 `/login.html` |

CSRF 约定：从 Cookie `XSRF-TOKEN` 读取并以请求头 `X-XSRF-TOKEN` 回传；缺失或不匹配返回 403 `forbidden`。

### A.4 安全与已知限制

- H2 控制台默认关闭（`/h2-console`）；如需开启须限制访问来源并叠加鉴权
- 内存数据库重启即重置；默认账号仅用于本地演示，不得带入生产
- Vue 运行时依赖 unpkg CDN，离线环境需替换为本地 `vue.global.prod.js`
- Session 未配置集群共享，多实例部署需粘性会话或外置 Session 存储
- 登录模块使用 `@SpringBootTest` + MockMvc 集成测试（7 个用例），与原有切片测试合计 10 个用例
