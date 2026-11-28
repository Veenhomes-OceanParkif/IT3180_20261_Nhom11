package com.bluemoon.aas.dto;

import com.bluemoon.aas.entity.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO thay đổi trạng thái tài khoản – UC-AAS-003 LC2
 * PATCH /api/v1/admin/accounts/{id}/status
 */
@Getter
@Setter
public class UpdateStatusRequest {

    @NotNull(message = "Trạng thái không được để trống")
    private UserStatus status;

    private String reason;
}
