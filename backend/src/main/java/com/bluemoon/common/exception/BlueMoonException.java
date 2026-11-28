package com.bluemoon.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Exception nghiệp vụ chuẩn của BlueMoon
 */
@Getter
public class BlueMoonException extends RuntimeException {

    private final HttpStatus status;
    private final String messageVi;

    public BlueMoonException(HttpStatus status, String messageVi) {
        super(messageVi);
        this.status = status;
        this.messageVi = messageVi;
    }

    public static BlueMoonException badRequest(String messageVi) {
        return new BlueMoonException(HttpStatus.BAD_REQUEST, messageVi);
    }

    public static BlueMoonException unauthorized(String messageVi) {
        return new BlueMoonException(HttpStatus.UNAUTHORIZED, messageVi);
    }

    public static BlueMoonException forbidden(String messageVi) {
        return new BlueMoonException(HttpStatus.FORBIDDEN, messageVi);
    }

    public static BlueMoonException notFound(String messageVi) {
        return new BlueMoonException(HttpStatus.NOT_FOUND, messageVi);
    }

    public static BlueMoonException conflict(String messageVi) {
        return new BlueMoonException(HttpStatus.CONFLICT, messageVi);
    }

    public static BlueMoonException locked(String messageVi) {
        return new BlueMoonException(HttpStatus.LOCKED, messageVi);
    }

    public static BlueMoonException internalError(String messageVi) {
        return new BlueMoonException(HttpStatus.INTERNAL_SERVER_ERROR, messageVi);
    }
}
