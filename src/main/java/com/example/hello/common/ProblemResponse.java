package com.example.hello.common;

/** RFC 7807 application/problem+json 响应体（Spring Boot 2.7 无原生 ProblemDetail）。 */
public final class ProblemResponse extends ApiResponse {

    private final String type;
    private final String title;
    private final int status;
    private final String detail;
    private final String instance;

    public ProblemResponse(ErrorCode errorCode, String detail, String instance, String requestId) {
        super(requestId);
        if (errorCode == null) {
            throw new IllegalArgumentException("errorCode must not be null");
        }
        this.type = errorCode.getType();
        this.title = errorCode.getTitle();
        this.status = errorCode.getStatus();
        this.detail = detail;
        this.instance = instance;
    }

    public static ProblemResponse of(ErrorCode errorCode, String detail, String instance) {
        return new ProblemResponse(errorCode, detail, instance, currentRequestId());
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public int getStatus() {
        return status;
    }

    public String getDetail() {
        return detail;
    }

    public String getInstance() {
        return instance;
    }
}
