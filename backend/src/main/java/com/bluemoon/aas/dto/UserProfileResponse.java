package com.bluemoon.aas.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * DTO xem thông tin cá nhân – UC-AAS-002, GET /api/v1/me
 */
@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserProfileResponse {
    private final Long id;
    private final String username;      // read-only
    private final String fullName;
    private final String role;          // read-only
    private final String phone;
    private final String email;
    private final String status;
    private final boolean mustChangePassword;
    private final LocalDateTime lastLoginAt;
    private final Long employeeId;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
}
