package com.socialmedia.exception;

import com.socialmedia.dto.ApiResult;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiErrors {
    private static final Logger LOG = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<?> missing() {
        return error(404, "接口或资源不存在");
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingRequestValueException.class,
                       HttpMessageNotReadableException.class})
    ResponseEntity<?> parameter() {
        return error(400, "请求参数格式错误");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<?> method(HttpRequestMethodNotSupportedException exception) {
        return ResponseEntity.status(405).headers(exception.getHeaders())
            .body(new ApiResult<>("METHOD_NOT_ALLOWED", "请求方法不受支持", null));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> status(ResponseStatusException exception) {
        return error(exception.getStatusCode().value(), exception.getReason() == null ? "请求失败" : exception.getReason());
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<?> auth(AuthenticationException exception) {
        LOG.warn("authentication result=rejected type={}", exception.getClass().getSimpleName());
        return error(exception instanceof org.springframework.security.authentication.DisabledException ? 403 : 401,
            exception instanceof org.springframework.security.authentication.DisabledException ? "账号已停用" : "用户名或密码错误");
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<?> duplicate() {
        return error(409, "用户名已存在或唯一标识冲突");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> validation(MethodArgumentNotValidException exception) {
        String field = exception.getBindingResult().getFieldErrors().stream()
            .map(e -> e.getField() + " " + e.getDefaultMessage()).findFirst().orElse("字段无效");
        return error(400, "请检查输入：" + field);
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<?> database(DataAccessException exception) {
        LOG.error("database operation failed type={}", exception.getClass().getSimpleName());
        return error(503, "数据服务暂时不可用");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception exception) {
        var frames = exception.getStackTrace();
        LOG.error("request processing failed type={} source={}", exception.getClass().getSimpleName(),
                  frames.length == 0 ? "(unknown)" : frames[0]);
        return error(500, "服务暂时不可用，请稍后重试");
    }

    private static ResponseEntity<?> error(int status, String message) {
        String code = switch (status) {
            case 400 -> "INVALID_PARAMETER";
            case 401 -> "UNAUTHORIZED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 409 -> "CONFLICT";
            case 429 -> "TOO_MANY_REQUESTS";
            case 503 -> "SERVICE_UNAVAILABLE";
            default -> "REQUEST_FAILED";
        };
        return ResponseEntity.status(status).body(new ApiResult<>(code, message, null));
    }
}

