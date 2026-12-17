package com.adplatform.exception;

import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {

  @ExceptionHandler(
    org.springframework.web.servlet.resource.NoResourceFoundException.class
  )
  ResponseEntity<?> missing() {
    return ResponseEntity.status(404).body(
      Map.of("message", "接口或资源不存在")
    );
  }

  @ExceptionHandler(
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class
  )
  ResponseEntity<?> parameter() {
    return ResponseEntity.badRequest().body(
      Map.of("message", "请求参数格式错误")
    );
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> status(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(
      Map.of("message", e.getReason() == null ? "请求失败" : e.getReason())
    );
  }

  @ExceptionHandler(AuthenticationException.class)
  ResponseEntity<?> auth(AuthenticationException e) {
    return ResponseEntity.status(401).body(
      Map.of(
        "message",
        e instanceof DisabledException ? "账号已停用" : "账号不存在或密码错误"
      )
    );
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(
      Map.of("message", "用户名已存在或唯一标识冲突")
    );
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> validation(MethodArgumentNotValidException e) {
    return ResponseEntity.badRequest().body(
      Map.of(
        "message",
        "请检查输入：" +
          e
            .getBindingResult()
            .getFieldErrors()
            .stream()
            .map(f -> f.getField() + " " + f.getDefaultMessage())
            .findFirst()
            .orElse("字段无效")
      )
    );
  }

  @ExceptionHandler(
    org.springframework.http.converter.HttpMessageNotReadableException.class
  )
  ResponseEntity<?> json() {
    return ResponseEntity.badRequest().body(Map.of("message", "请求格式错误"));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected() {
    return ResponseEntity.internalServerError().body(
      Map.of("message", "服务暂时不可用，请稍后重试")
    );
  }
}
