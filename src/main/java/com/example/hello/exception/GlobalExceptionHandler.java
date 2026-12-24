package com.example.hello.exception;

import com.example.hello.common.ApiResponse;
import com.example.hello.common.ErrorCode;
import com.example.hello.common.ProblemResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import javax.servlet.http.HttpServletRequest;
import javax.validation.ConstraintViolationException;

/** 全局异常处理：统一输出 RFC 7807 problem+json，500 不泄露堆栈。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json;charset=UTF-8");
    private static final String BAD_REQUEST_DETAIL = "Invalid request parameter";
    private static final String INTERNAL_ERROR_DETAIL = "An unexpected error occurred";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ProblemResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
        return problem(ex.getErrorCode(), ex.getMessage(), request);
    }

    @ExceptionHandler({ConstraintViolationException.class,
            MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class})
    public ResponseEntity<ProblemResponse> handleBadRequest(Exception ex, HttpServletRequest request) {
        log.warn("Bad request, requestId={}, reason={}", ApiResponse.currentRequestId(), ex.getClass().getSimpleName());
        return problem(ErrorCode.INVALID_PARAMETER, BAD_REQUEST_DETAIL, request);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ProblemResponse> handleNotFound(HttpServletRequest request) {
        return problem(ErrorCode.NOT_FOUND, "Resource not found", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemResponse> handleMethodNotAllowed(HttpServletRequest request) {
        return problem(ErrorCode.METHOD_NOT_ALLOWED, "HTTP method not supported", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception, requestId={}", ApiResponse.currentRequestId(), ex);
        return problem(ErrorCode.INTERNAL_SERVER_ERROR, INTERNAL_ERROR_DETAIL, request);
    }

    private ResponseEntity<ProblemResponse> problem(ErrorCode code, String detail, HttpServletRequest request) {
        String instance = request.getRequestURI();
        ProblemResponse body = new ProblemResponse(code, detail, instance, ApiResponse.currentRequestId());
        return ResponseEntity.status(code.getStatus()).contentType(PROBLEM_JSON).body(body);
    }
}
