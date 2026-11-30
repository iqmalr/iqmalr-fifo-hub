package com.iqmalr.iqmalrfifohub.exception;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.model.response.CommonResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonResponse<Void>> handleValidation(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return build(HttpStatus.BAD_REQUEST, Constant.VALIDATION_FAILED + " (" + detail + ")");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class, ConstraintViolationException.class})
    public ResponseEntity<CommonResponse<Void>> handleMalformed(Exception e) {
        return build(HttpStatus.BAD_REQUEST, Constant.MALFORMED_REQUEST);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<CommonResponse<Void>> handleStatus(ResponseStatusException e) {
        return build(HttpStatus.valueOf(e.getStatusCode().value()), e.getReason());
    }

    @ExceptionHandler({BadCredentialsException.class})
    public ResponseEntity<CommonResponse<Void>> handleBadCredentials(AuthenticationException e) {
        return build(HttpStatus.UNAUTHORIZED, Constant.INVALID_CREDENTIAL);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<CommonResponse<Void>> handleAuthentication(AuthenticationException e) {
        return build(HttpStatus.UNAUTHORIZED, Constant.UNAUTHENTICATED);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonResponse<Void>> handleDenied(AccessDeniedException e) {
        return build(HttpStatus.FORBIDDEN, Constant.ACCESS_DENIED);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<CommonResponse<Void>> handleIntegrity(DataIntegrityViolationException e) {
        return build(HttpStatus.CONFLICT, Constant.DATA_CONFLICT);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<CommonResponse<List<com.iqmalr.iqmalrfifohub.model.response.ShortageResponse>>> handleStock(InsufficientStockException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                CommonResponse.<List<com.iqmalr.iqmalrfifohub.model.response.ShortageResponse>>builder()
                        .statusCode(HttpStatus.UNPROCESSABLE_ENTITY.value())
                        .message(e.getMessage())
                        .data(e.getShortages())
                        .build());
    }

    // Anything else: framework errors that carry their own status (404 route, 405 ...) keep it; the rest is a 500 without internals.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonResponse<Void>> handleOther(Exception e) {
        if (e instanceof ErrorResponse er) {
            HttpStatus status = HttpStatus.valueOf(er.getStatusCode().value());
            return build(status, status.getReasonPhrase());
        }
        log.error("Unhandled exception", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, Constant.INTERNAL_ERROR);
    }

    private static ResponseEntity<CommonResponse<Void>> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(CommonResponse.<Void>builder()
                .statusCode(status.value())
                .message(message)
                .build());
    }
}
