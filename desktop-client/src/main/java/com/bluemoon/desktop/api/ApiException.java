package com.bluemoon.desktop.api;

import java.util.List;

/** Lỗi trả về từ backend (message tiếng Việt) hoặc lỗi kết nối (status = 0). */
public class ApiException extends Exception {

    private final int status;
    private final List<String> fieldErrors;

    public ApiException(int status, String message, List<String> fieldErrors) {
        super(message);
        this.status = status;
        this.fieldErrors = fieldErrors == null ? List.of() : fieldErrors;
    }

    public int getStatus() {
        return status;
    }

    /** Thông báo đầy đủ: message + từng lỗi theo trường (nếu có). */
    public String fullMessage() {
        if (fieldErrors.isEmpty()) return getMessage();
        return getMessage() + "\n- " + String.join("\n- ", fieldErrors);
    }
}
