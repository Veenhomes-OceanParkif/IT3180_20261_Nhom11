package com.bluemoon.aas.dto;

import com.bluemoon.aas.entity.UserAccount;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * DTO thông tin tài khoản cho ADMIN – UC-AAS-003
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccountResponse {
    private final Long id;
    private final String username;
    private final String fullName;
    private final String role;
    private final String status;
    private final String phone;
    private final String email;
    private final boolean mustChangePassword;
    private final Long employeeId;
    private final LocalDateTime lastLoginAt;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public static AccountResponse from(UserAccount u) {
        return AccountResponse.builder()
                .id(u.getId())
                .username(u.getUsername())
                .fullName(u.getFullName())
                .role(u.getRole().name())
                .status(u.getStatus().name())
                .phone(u.getPhone())
                .email(u.getEmail())
                .mustChangePassword(u.isMustChangePassword())
                .employeeId(u.getEmployeeId())
                .lastLoginAt(u.getLastLoginAt())
                .createdAt(u.getCreatedAt())
                .updatedAt(u.getUpdatedAt())
                .build();
    }
}
