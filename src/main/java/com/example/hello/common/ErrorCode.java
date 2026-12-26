package com.example.hello.common;

/** 与 docs/spec.md 第 4 章一致的错误码定义，type 采用 RFC 7807 URN。 */
public enum ErrorCode {

    INVALID_PARAMETER(400, "invalid-parameter", "Invalid Request Parameter"),
    UNAUTHORIZED(401, "unauthorized", "Unauthorized"),
    FORBIDDEN(403, "forbidden", "Forbidden"),
    NOT_FOUND(404, "not-found", "Not Found"),
    METHOD_NOT_ALLOWED(405, "method-not-allowed", "Method Not Allowed"),
    INTERNAL_SERVER_ERROR(500, "internal-server-error", "Internal Server Error");

    private final int status;
    private final String code;
    private final String title;

    ErrorCode(int status, String code, String title) {
        this.status = status;
        this.code = code;
        this.title = title;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public String getType() {
        return "urn:problem:hello-service:" + code;
    }
}
