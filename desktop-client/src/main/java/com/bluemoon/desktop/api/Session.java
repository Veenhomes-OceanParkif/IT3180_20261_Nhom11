package com.bluemoon.desktop.api;

import com.fasterxml.jackson.databind.JsonNode;

/** Phiên đăng nhập hiện tại: người dùng, vai trò và client đã gắn token. */
public class Session {

    private final ApiClient api;
    private JsonNode user;

    public Session(ApiClient api, JsonNode loginData) {
        this.api = api;
        this.user = loginData.path("user");
        api.setToken(loginData.path("accessToken").asText());
    }

    public ApiClient api() {
        return api;
    }

    public String role() {
        return user.path("role").asText();
    }

    public String username() {
        return user.path("username").asText();
    }

    public String fullName() {
        return user.path("fullName").asText();
    }

    public boolean mustChangePassword() {
        return user.path("mustChangePassword").asBoolean(false);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role());
    }

    public boolean isAccountant() {
        return "ACCOUNTANT".equals(role());
    }

    /** HOM: Chỉ RESIDENT_MANAGER được ghi; ADMIN và ACCOUNTANT chỉ xem/xuất (UC-HOM-001 LC4). */
    public boolean canWriteHom() {
        return "RESIDENT_MANAGER".equals(role());
    }

    /** Sau đổi mật khẩu backend cấp token mới. */
    public void applyNewLogin(JsonNode loginData) {
        this.user = loginData.path("user");
        api.setToken(loginData.path("accessToken").asText());
    }
}
