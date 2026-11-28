package com.bluemoon.aas.dto;

import com.bluemoon.aas.entity.UserRole;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO tạo tài khoản – UC-AAS-003, POST /api/v1/admin/accounts
 */
@Getter
@Setter
public class CreateAccountRequest {

    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3 đến 50 ký tự")
    @Pattern(regexp = "^\\S+$", message = "Tên đăng nhập không được chứa dấu cách")
    private String username;

    @NotBlank(message = "Họ và tên không được để trống")
    @Size(max = 150, message = "Họ và tên không được quá 150 ký tự")
    private String fullName;

    @NotNull(message = "Vai trò không được để trống")
    private UserRole role;

    @NotBlank(message = "Mật khẩu tạm thời không được để trống")
    @Size(min = 8, message = "Mật khẩu tạm thời phải có ít nhất 8 ký tự")
    private String temporaryPassword;

    @Pattern(regexp = "^\\d{10}$", message = "Số điện thoại phải đúng 10 chữ số")
    private String phone;

    @Email(message = "Địa chỉ email không hợp lệ")
    @Size(max = 150, message = "Email không được quá 150 ký tự")
    private String email;

    private Long employeeId;
}
