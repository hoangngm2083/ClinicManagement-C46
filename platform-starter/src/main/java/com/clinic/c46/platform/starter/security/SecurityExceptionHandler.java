package com.clinic.c46.platform.starter.security;

import com.clinic.c46.platform.starter.exception.BaseGlobalExceptionHandler.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;

/**
 * Maps the two Spring Security failures to 401/403.
 *
 * <p>Both are {@code RuntimeException}s, so without this advice
 * {@code BaseGlobalExceptionHandler} would answer a denied request with 400.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class SecurityExceptionHandler {

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleUnauthenticated(AuthenticationException ex) {
        return build(HttpStatus.UNAUTHORIZED, "Chưa đăng nhập!", "Yêu cầu cần thông tin đăng nhập hợp lệ.", ex);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "Không có quyền!", "Bạn không có quyền thực hiện thao tác này.", ex);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String error, String message, Exception ex) {
        // The message returned to the caller says nothing about what exists; the log keeps the detail.
        log.warn("{}: {}", error, ex.getMessage());

        return ResponseEntity.status(status)
                .body(ErrorResponse.builder()
                        .timestamp(LocalDateTime.now())
                        .status(status.value())
                        .error(error)
                        .message(message)
                        .build());
    }
}
