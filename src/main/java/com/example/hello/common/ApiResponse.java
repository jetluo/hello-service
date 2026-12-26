package com.example.hello.common;

import org.slf4j.MDC;

import java.time.Instant;
import java.util.UUID;

/**
 * 统一响应基类：所有成功响应与错误响应共享 requestId 与 timestamp。
 * 不套 code/data 外层包装，以保持 docs/spec.md 定义的平铺接口契约。
 */
public abstract class ApiResponse {

    private final String requestId;
    private final String timestamp;

    protected ApiResponse(String requestId) {
        this.requestId = requestId;
        this.timestamp = Instant.now().toString();
    }

    public String getRequestId() {
        return requestId;
    }

    public String getTimestamp() {
        return timestamp;
    }

    /** 优先取 MDC 中的 requestId（由后续过滤器注入），否则生成 UUID v4。 */
    public static String currentRequestId() {
        String id = MDC.get("requestId");
        return (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
    }
}
