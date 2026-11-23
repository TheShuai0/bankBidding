package com.bankBidding.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<R<Void>> handleBiz(BizException e, HttpServletRequest req) {
        if (e.getCode() == ErrorCode.UNAUTHORIZED.code()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(R.fail(e.getCode(), e.getMessage()));
        }
        if (e.getCode() == ErrorCode.FORBIDDEN.code()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(R.fail(e.getCode(), e.getMessage()));
        }
        if (e.getCode() >= 40901 && e.getCode() <= 40906) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(R.fail(e.getCode(), e.getMessage()));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(R.fail(e.getCode(), e.getMessage()));
    }

    /** 请求体解析失败（含时间格式不对）→ 400，避免前端只看到"服务繁忙" */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<R<Void>> handleUnreadable(
            org.springframework.http.converter.HttpMessageNotReadableException e) {
        String msg = "请求参数格式不正确，请检查时间（yyyy-MM-dd HH:mm:ss）等字段";
        Throwable cause = e.getCause();
        if (cause instanceof com.fasterxml.jackson.databind.JsonMappingException jme
                && !jme.getPath().isEmpty()) {
            msg = "字段「" + jme.getPath().get(0).getFieldName() + "」格式不正确";
            if (jme.getOriginalMessage() != null && jme.getOriginalMessage().contains("时间格式")) {
                msg = jme.getOriginalMessage();
            }
        }
        log.warn("bad request body: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(R.fail(ErrorCode.PARAM_INVALID.code(), msg));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> handleValid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " " + f.getDefaultMessage())
                .collect(Collectors.joining("；"));
        return R.fail(ErrorCode.PARAM_INVALID.code(), msg.isEmpty() ? "参数校验失败" : msg);
    }

    @ExceptionHandler(BindException.class)
    public R<Void> handleBind(BindException e) {
        String msg = e.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        return R.fail(ErrorCode.PARAM_INVALID.code(), msg.isEmpty() ? "参数校验失败" : msg);
    }

    @ExceptionHandler({MissingServletRequestParameterException.class,
            HttpRequestMethodNotSupportedException.class,
            IllegalArgumentException.class})
    public R<Void> handleBadRequest(Exception e) {
        return R.fail(ErrorCode.PARAM_INVALID.code(), e.getMessage());
    }

    @ExceptionHandler(org.springframework.dao.DuplicateKeyException.class)
    public ResponseEntity<R<Void>> handleDuplicate(org.springframework.dao.DuplicateKeyException e) {
        String msg = String.valueOf(e.getMostSpecificCause() == null ? e.getMessage() : e.getMostSpecificCause().getMessage());
        String hint = "编码或名称重复，请修改后重试";
        if (msg.contains("uk_season_code")) {
            hint = "该赛季编码已存在，请换一个编码";
        } else if (msg.contains("uk_org_code")) {
            hint = "该机构编码已存在，请换一个编码";
        } else if (msg.contains("uk_org_name")) {
            hint = "该机构名称已存在，请换一个名称";
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(R.fail(ErrorCode.PARAM_INVALID.code(), hint));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<R<Void>> handleNoResource(NoResourceFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(R.fail(ErrorCode.NOT_FOUND.code(), "接口不存在"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleOther(Exception e, HttpServletRequest req) {
        String traceId = (String) req.getAttribute(TraceIdFilter.TRACE_ID);
        log.error("unhandled exception traceId={} uri={}", traceId, req.getRequestURI(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(R.fail(ErrorCode.SERVER_ERROR.code(),
                        ErrorCode.SERVER_ERROR.message() + "（traceId:" + traceId + "）"));
    }
}