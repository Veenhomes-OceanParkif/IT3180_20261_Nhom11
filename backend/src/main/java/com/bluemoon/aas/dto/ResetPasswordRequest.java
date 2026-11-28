package com.bluemoon.aas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO đặt lại mật khẩu tạm thời bởi ADMIN – UC-AAS-003 LC4
 */
@Getter
@Setter
public class ResetPasswordRequest {

    @NotBlank(message = "Mật khẩu tạm thời không được để trống")
    @Size(min = 8, message = "Mật khẩu tạm thời phải có ít nhất 8 ký tự")
    private String temporaryPassword;
}
