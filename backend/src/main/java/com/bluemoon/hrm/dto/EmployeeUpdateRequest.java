package com.bluemoon.hrm.dto;

import com.bluemoon.hrm.entity.EmploymentStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** Cập nhật từng phần: trường null nghĩa là không đổi. Không sửa mã, CCCD, ngày sinh. */
@Getter
@Setter
public class EmployeeUpdateRequest {

    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    private String fullName;

    @Pattern(regexp = "\\d{10}", message = "Số điện thoại phải đúng 10 chữ số")
    private String phone;

    @Email(message = "Email không đúng định dạng")
    @Size(max = 150, message = "Email tối đa 150 ký tự")
    private String email;

    private Long departmentId;

    private Long jobPositionId;

    private EmploymentStatus status;

    private LocalDate hiredOn;
}