package com.pydlove.workcove.shared.interfaces.rest;

import com.pydlove.workcove.shared.domain.AuthenticationException;
import com.pydlove.workcove.shared.domain.CodexSessionBusyException;
import com.pydlove.workcove.shared.domain.CodexTurnInactiveException;
import com.pydlove.workcove.shared.domain.CodexUnavailableException;
import com.pydlove.workcove.shared.domain.DomainException;
import com.pydlove.workcove.shared.interfaces.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> authentication(AuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of("UNAUTHORIZED", exception.getMessage()));
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiError> domain(DomainException exception) {
        return ResponseEntity.badRequest()
                .body(ApiError.of("INVALID_REQUEST", exception.getMessage()));
    }

    @ExceptionHandler(CodexSessionBusyException.class)
    public ResponseEntity<ApiError> codexSessionBusy(
            CodexSessionBusyException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(
                        "CODEX_SESSION_BUSY",
                        exception.getMessage()));
    }

    @ExceptionHandler(CodexTurnInactiveException.class)
    public ResponseEntity<ApiError> codexTurnInactive(
            CodexTurnInactiveException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(
                        "CODEX_TURN_INACTIVE",
                        exception.getMessage()));
    }

    @ExceptionHandler(CodexUnavailableException.class)
    public ResponseEntity<ApiError> codexUnavailable(
            CodexUnavailableException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of(
                        "CODEX_UNAVAILABLE",
                        exception.getMessage()));
    }
}
