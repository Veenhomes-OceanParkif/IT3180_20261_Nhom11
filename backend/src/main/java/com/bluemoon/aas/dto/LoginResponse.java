package com.bluemoon.aas.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

/**
 * DTO phản hồi đăng nhập thành công – UC-AAS-001
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LoginResponse {

    private final String accessToken;
    private final String tokenType;
    private final long expiresIn;
    private final UserInfo user;

    @Getter
    @Builder
    public static class UserInfo {
        private final Long id;
        private final String username;
        private final String fullName;
        private final String role;
        private final String status;
        private final boolean mustChangePassword;
        private final String lastLoginAt;
    }
}
