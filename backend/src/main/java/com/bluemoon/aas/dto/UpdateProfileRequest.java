package com.bluemoon.aas.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO cập nhật thông tin cá nhân – UC-AAS-002, PUT /api/v1/me
 */
@Getter
@Setter
public class UpdateProfileRequest {

    @Size(min = 1, max = 150, message = "Họ và tên phải từ 1 đến 150 ký tự")
    private String fullName;

    @Pattern(regexp = "^$|^\\d{10}$", message = "Số điện thoại phải đúng 10 chữ số")
    private String phone;

    @Email(message = "Địa chỉ email không hợp lệ")
    @Size(max = 150, message = "Email không được quá 150 ký tự")
    private String email;
}
