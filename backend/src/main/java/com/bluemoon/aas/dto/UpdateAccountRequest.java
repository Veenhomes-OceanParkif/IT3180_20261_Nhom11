package com.bluemoon.aas.dto;

import com.bluemoon.aas.entity.UserRole;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO cập nhật tài khoản bởi ADMIN – UC-AAS-003, PUT /api/v1/admin/accounts/{id}
 */
@Getter
@Setter
public class UpdateAccountRequest {

    @Size(min = 1, max = 150, message = "Họ và tên phải từ 1 đến 150 ký tự")
    private String fullName;

    private UserRole role;

    @Pattern(regexp = "^\\d{10}$", message = "Số điện thoại phải đúng 10 chữ số")
    private String phone;

    @Email(message = "Địa chỉ email không hợp lệ")
    @Size(max = 150, message = "Email không được quá 150 ký tự")
    private String email;

    private Long employeeId;
}
